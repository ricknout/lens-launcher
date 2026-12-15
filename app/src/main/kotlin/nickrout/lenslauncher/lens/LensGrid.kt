package nickrout.lenslauncher.lens

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.theme.BodyStyle
import nickrout.lenslauncher.widgets.LocalWallpaperContent
import nickrout.lenslauncher.widgets.WallpaperContent

/** One app as the lens draws it. */
@Stable
data class LensItem(val key: AppKey, val label: String, val icon: Bitmap, val isNew: Boolean = false)

/** Mutable gesture state shared between pointer handling and drawing. */
@Stable
internal class LensGestureState {
    var touch: Offset? by mutableStateOf(null)
    var moving: Boolean by mutableStateOf(false)
    var hiding: Boolean = false
    var size: IntSize by mutableStateOf(IntSize.Zero)

    /** The app whose menu is held open, or -1. While it's open the lens stays still. */
    var menuIndex: Int by mutableIntStateOf(-1)

    /** The held app's magnified icon, which the menu sits above. */
    var menuAnchor: Rect = Rect.Zero

    /** The menu's items, once loaded, and each one's layout, hit-tested as drawn when the finger moves. */
    var menuEntries: List<LensMenuEntry> by mutableStateOf(emptyList())
    val menuItems = mutableMapOf<Int, LayoutCoordinates>()

    /** The menu item under the finger, or -1. */
    var menuHover: Int by mutableIntStateOf(-1)

    fun closeMenu() {
        menuIndex = -1
        menuEntries = emptyList()
        menuItems.clear()
        menuHover = -1
    }
}

/**
 * The equispaced app grid with the graphical fisheye lens.
 *
 * Touch down then drag past the touch slop to raise the lens; release to lower it and launch the app beneath.
 * A tap without dragging launches the app under the finger straight away.
 *
 * With [holdDelayMs], resting on one app in the raised lens for that long opens its menu from [loadMenu] above it.
 * The lens then stays still and the finger moves through the menu instead: releasing on an item runs it, releasing
 * on the held app still launches it, and releasing anywhere else cancels.
 *
 * With [onSwipeUp] or [onSwipeDown], two fingers that touch down together (the second within
 * [TWO_FINGER_WINDOW_MS], before the lens rises) and swipe up or down call it instead: the lens never rises and
 * nothing launches. Moved sideways instead, they drag [pageDrag], home's pages. A second finger at any other time is
 * ignored, as before.
 *
 * @param onLaunch called with the app and its resting bounds in this composable's coordinates
 * @param resetKey change to drop any in-progress lens, e.g. when Home is pressed
 */
@Composable
fun LensGrid(
    items: List<LensItem>,
    style: LensStyle,
    onLaunch: (LensItem, Rect) -> Unit,
    modifier: Modifier = Modifier,
    insets: LensInsets = LensInsets(),
    resetKey: Any? = null,
    holdDelayMs: Int? = null,
    loadMenu: suspend (LensItem) -> List<LensMenuEntry> = { emptyList() },
    /** Whether to draw [style]'s background, or leave it to [lensBackground] behind more than the lens. */
    drawBackground: Boolean = true,
    onSwipeUp: (() -> Unit)? = null,
    onSwipeDown: (() -> Unit)? = null,
    pageDrag: PageDrag? = null,
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val state = remember { LensGestureState() }
    // How far the lens is shown, by how far it visibly moves icons (see LensEngine.compute), so the preview's spring
    // looks the same here. Lower bound 0: the spring overshoots above 1 (the bounce) but must not go below 0, which
    // would invert the lens. Lowering stops as soon as it reaches 0, so the app launches without waiting to settle.
    val multiplier = remember { Animatable(0f).apply { updateBounds(lowerBound = 0f) } }
    val drawEngine = remember { LensEngine() }
    val touchEngine = remember { LensEngine() }
    val textMeasurer = rememberTextMeasurer()

    val currentItems by rememberUpdatedState(items)
    val currentStyle by rememberUpdatedState(style)
    val currentInsets by rememberUpdatedState(insets)
    val currentOnLaunch by rememberUpdatedState(onLaunch)
    val currentHoldDelayMs by rememberUpdatedState(holdDelayMs)
    val currentLoadMenu by rememberUpdatedState(loadMenu)
    val currentOnSwipeUp by rememberUpdatedState(onSwipeUp)
    val currentOnSwipeDown by rememberUpdatedState(onSwipeDown)
    val currentPageDrag by rememberUpdatedState(pageDrag)
    val swipeDistancePx = with(density) { TWO_FINGER_SWIPE_DISTANCE.toPx() }
    val scrim = if (LocalWallpaperContent.current.darkContent) Color.White else Color.Black
    var boxCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val iconSizePx = with(density) { style.iconSize.toPx() }
    val touchSelectionSizePx = with(density) { TOUCH_SELECTION_SIZE.toPx() }
    val touchSelectionPath = rememberShapePath(style.iconShape, touchSelectionSizePx)
    val currentIconSizePx by rememberUpdatedState(iconSizePx)

    fun selectionAt(touch: Offset?, m: Float): Int = touchEngine.compute(
        currentItems.size,
        state.size,
        currentInsets,
        currentIconSizePx,
        touch,
        m,
        currentStyle,
    )

    fun launch(index: Int) {
        val item = currentItems.getOrNull(index) ?: return
        touchEngine.compute(currentItems.size, state.size, currentInsets, currentIconSizePx, null, 0f, currentStyle)
        currentOnLaunch(item, touchEngine.rect(index))
    }

    fun openMenu(index: Int) {
        if (index < 0) return
        touchEngine.compute(
            currentItems.size,
            state.size,
            currentInsets,
            currentIconSizePx,
            state.touch,
            multiplier.value,
            currentStyle,
        )
        state.menuAnchor = touchEngine.rect(index)
        state.menuIndex = index
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    LaunchedEffect(resetKey) {
        multiplier.snapTo(0f)
        state.touch = null
        state.moving = false
        state.hiding = false
        state.closeMenu()
    }

    // Loads the held app's menu as it opens.
    LaunchedEffect(state.menuIndex) {
        val item = currentItems.getOrNull(state.menuIndex) ?: return@LaunchedEffect
        state.menuEntries = currentLoadMenu(item)
    }

    // A tick as the finger moves onto each menu item.
    LaunchedEffect(Unit) {
        snapshotFlow { state.menuHover }.distinctUntilChanged().collect { if (it >= 0) view.hoverTick() }
    }

    // Hover haptics: tick each time the finger enters an icon while the lens is up.
    LaunchedEffect(Unit) {
        snapshotFlow { if (state.moving) selectionAt(state.touch, multiplier.value) else -1 }
            .distinctUntilChanged()
            .collect { index ->
                if (index >= 0 && !state.hiding && currentStyle.hapticOnHover) view.hoverTick()
            }
    }

    // The settings body style (Google Sans Flex, 18sp), white with a soft shadow to read over any wallpaper.
    val labelStyle = BodyStyle.copy(
        color = Color.White,
        shadow = Shadow(
            color = Color(0x80000000),
            offset = Offset(1f, 1f) * density.density,
            blurRadius = density.density,
        ),
    )
    val iconPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG) }
    val iconRect = remember { RectF() }

    Box(modifier.onGloballyPositioned { boxCoordinates = it }) {
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged { state.size = it }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (state.hiding) {
                            // An app is about to launch; ignore touches until the lens is down.
                            do {
                                val event = awaitPointerEvent()
                            } while (event.changes.any { it.pressed })
                            return@awaitEachGesture
                        }
                        val origin = down.position.nonNegative()
                        state.touch = origin
                        state.moving = false
                        var released = false
                        var releasedAt = origin
                        // The app the finger rests on in the raised lens, where, and for how long, to open its menu.
                        // The time is added up from the checks and events, so it follows the frame clock in tests.
                        var holdIndex = -1
                        var holdOrigin = origin
                        var held = 0L
                        // Two fingers that landed together: a swipe, or a drag of home's pages.
                        var twoFingers: TwoFingerGesture? = null
                        try {
                            while (true) {
                                val holdDelay = currentHoldDelayMs
                                val holding = holdDelay != null && state.moving && state.menuIndex < 0
                                // A resting finger sends no events, yet the lens keeps growing under it and the hold
                                // keeps running, so the wait is timed out to check on both.
                                val event = if (holding) {
                                    withTimeoutOrNull(HOLD_CHECK_MS) { awaitPointerEvent() }
                                } else {
                                    awaitPointerEvent()
                                }
                                if (event == null) {
                                    val index = selectionAt(state.touch, multiplier.value)
                                    if (index != holdIndex) {
                                        holdIndex = index
                                        held = 0L
                                    } else {
                                        held += HOLD_CHECK_MS
                                        if (index >= 0 && held >= holdDelay!!) openMenu(index)
                                    }
                                    continue
                                }
                                val twoFingerUse = currentOnSwipeUp != null || currentOnSwipeDown != null ||
                                    currentPageDrag != null
                                if (twoFingerUse && twoFingers == null && !state.moving && state.menuIndex < 0) {
                                    val pressed = event.changes.filter { it.pressed }
                                    val late = event.changes.maxOf { it.uptimeMillis } - down.uptimeMillis
                                    if (pressed.size >= 2 && late <= TWO_FINGER_WINDOW_MS) {
                                        twoFingers = TwoFingerGesture(
                                            start = pressed.midpoint(),
                                            slop = viewConfiguration.touchSlop,
                                            swipeDistance = swipeDistancePx,
                                            onSwipeUp = currentOnSwipeUp,
                                            onSwipeDown = currentOnSwipeDown,
                                            pageDrag = currentPageDrag,
                                            swipe = { action ->
                                                if (currentStyle.hapticOnLaunch) view.confirmTick()
                                                action()
                                            },
                                        )
                                        state.touch = null
                                    }
                                }
                                val gesture = twoFingers
                                if (gesture != null) {
                                    // Every finger is the gesture's until they've all lifted; none raises the lens.
                                    event.changes.forEach { it.consume() }
                                    if (!gesture.onEvent(event)) break
                                    continue
                                }
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                val position = change.position.nonNegative()
                                if (!change.pressed) {
                                    released = true
                                    releasedAt = position
                                    break
                                }
                                if (state.menuIndex >= 0) {
                                    val box = boxCoordinates
                                    state.menuHover = state.menuItems.entries.firstOrNull { (_, item) ->
                                        box != null && item.isAttached &&
                                            box.localBoundingBoxOf(item).contains(position)
                                    }?.key ?: -1
                                    change.consume()
                                    continue
                                }
                                if (!state.moving && (position - origin).getDistance() > viewConfiguration.touchSlop) {
                                    state.moving = true
                                    scope.launch {
                                        multiplier.animateTo(1f, growthSpring(currentStyle.animationDurationMs))
                                    }
                                }
                                if (state.moving) {
                                    state.touch = position
                                    change.consume()
                                    val index = selectionAt(position, multiplier.value)
                                    if (index != holdIndex ||
                                        (position - holdOrigin).getDistance() > viewConfiguration.touchSlop
                                    ) {
                                        holdIndex = index
                                        holdOrigin = position
                                        held = 0L
                                    } else {
                                        held += change.uptimeMillis - change.previousUptimeMillis
                                    }
                                }
                            }
                        } finally {
                            val menuIndex = state.menuIndex
                            val entry = if (released) state.menuEntries.getOrNull(state.menuHover) else null
                            // With the menu open, the app opens only if the finger lifts where it held it: moving
                            // off both the app and the menu cancels.
                            val onHeldApp = state.menuAnchor.inflate(viewConfiguration.touchSlop).contains(releasedAt)
                            state.closeMenu()
                            entry?.run?.invoke()
                            val selected = when {
                                !released || entry != null -> -1
                                menuIndex >= 0 -> if (onHeldApp) menuIndex else -1
                                else -> selectionAt(state.touch, multiplier.value)
                            }
                            if (selected >= 0 && currentStyle.hapticOnLaunch) view.confirmTick()
                            if (state.moving) {
                                state.hiding = true
                                scope.launch {
                                    multiplier.animateTo(0f, growthSpring(currentStyle.animationDurationMs))
                                    state.touch = null
                                    state.moving = false
                                    state.hiding = false
                                    if (selected >= 0) launch(selected)
                                }
                            } else {
                                state.touch = null
                                if (selected >= 0) launch(selected)
                            }
                        }
                    }
                },
        ) {
            if (drawBackground) drawLensBackground(style, scrim)
            val touch = state.touch
            val m = multiplier.value
            val selected = drawEngine.compute(items.size, state.size, insets, iconSizePx, touch, m, style)
            val rects = drawEngine.rects
            val canvas = drawContext.canvas.nativeCanvas
            val tagRadius = 3.dp.toPx()
            val tagMargin = 6.dp.toPx()
            for (i in items.indices) {
                val o = i * 4
                iconRect.set(rects[o], rects[o + 1], rects[o + 2], rects[o + 3])
                canvas.drawBitmap(items[i].icon, null, iconRect, iconPaint)
                if (style.showNewAppTag && items[i].isNew) {
                    val center = Offset(iconRect.centerX(), iconRect.bottom + tagMargin)
                    drawCircle(Color(0x80000000), tagRadius, center + Offset(1f, 1f) * density.density)
                    drawCircle(style.highlightColor, tagRadius, center)
                }
            }
            if (style.showTouchSelection && touch != null && m > 0f) {
                val half = touchSelectionSizePx / 2f
                translate(touch.x - half, touch.y - half) {
                    drawPath(
                        touchSelectionPath,
                        color = style.highlightColor.copy(alpha = m),
                        style = Stroke(width = 3.dp.toPx()),
                    )
                }
            }
            if (style.showNameOnHover && state.moving && selected >= 0 && m > 0f && state.menuIndex < 0) {
                val layout = textMeasurer.measure(items[selected].label, labelStyle)
                val o = selected * 4
                val centerX = (rects[o] + rects[o + 2]) / 2f
                val x = (centerX - layout.size.width / 2f).coerceIn(
                    0f,
                    (size.width - layout.size.width).coerceAtLeast(0f),
                )
                val y = (rects[o + 1] - 8.dp.toPx() - layout.size.height).coerceAtLeast(0f)
                drawText(layout, topLeft = Offset(x, y), alpha = m)
            }
        }

        if (rememberTouchExplorationEnabled()) {
            AccessibleAppTargets(
                items,
                style,
                insets,
                iconSizePx,
                state.size,
                onClick = ::launch,
                loadMenu = if (holdDelayMs != null) loadMenu else null,
            )
        }

        AnimatedLensAppMenu(
            open = state.menuIndex >= 0 && state.menuEntries.isNotEmpty(),
            entries = state.menuEntries,
            anchor = state.menuAnchor,
            hovered = state.menuHover,
            insets = insets,
            onItemPositioned = { index, coordinates ->
                if (state.menuIndex >= 0) state.menuItems[index] = coordinates
            },
        )
    }
}

/**
 * Invisible, focusable targets over each icon's resting position, so screen-reader users can browse and
 * launch apps without the drag gesture.
 */
@Composable
private fun AccessibleAppTargets(
    items: List<LensItem>,
    style: LensStyle,
    insets: LensInsets,
    iconSizePx: Float,
    size: IntSize,
    onClick: (Int) -> Unit,
    loadMenu: (suspend (LensItem) -> List<LensMenuEntry>)?,
) {
    val engine = remember { LensEngine() }
    val scope = rememberCoroutineScope()
    // The app whose menu is open, by its key so it stays with the app if the list changes, and the menu's entries.
    var menu by remember { mutableStateOf<Pair<Any, List<LensMenuEntry>>?>(null) }
    if (size == IntSize.Zero) return
    engine.compute(items.size, size, insets, iconSizePx, null, 0f, style)
    val iconSizeDp = with(LocalDensity.current) { iconSizePx.toDp() }
    val menuLabel = stringResource(R.string.more_options)
    items.forEachIndexed { index, item ->
        val rect = engine.rect(index)
        Box(
            Modifier
                .offset { IntOffset(rect.left.roundToInt(), rect.top.roundToInt()) }
                .size(iconSizeDp)
                .semantics { contentDescription = item.label }
                // Holding on the lens opens an app's menu; a screen reader's long-press does here instead.
                .combinedClickable(
                    role = Role.Button,
                    onLongClickLabel = if (loadMenu != null) menuLabel else null,
                    onLongClick = loadMenu?.let { load ->
                        { scope.launch { menu = item.key to load(item) } }
                    },
                ) { onClick(index) },
        ) {
            val open = menu?.takeIf { it.first == item.key }
            LensAppMenuDropdown(open?.second.orEmpty(), expanded = open != null, onDismiss = { menu = null })
        }
    }
}

@Composable
private fun rememberTouchExplorationEnabled(): Boolean {
    val context = LocalContext.current
    val manager = remember { context.getSystemService(AccessibilityManager::class.java) }
    var enabled by remember { mutableStateOf(manager?.isTouchExplorationEnabled == true) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { enabled = it }
        manager?.addTouchExplorationStateChangeListener(listener)
        onDispose { manager?.removeTouchExplorationStateChangeListener(listener) }
    }
    return enabled
}

/**
 * The lens's background, behind whatever this modifies: [style]'s color, or over the wallpaper a soft scrim at the
 * top and bottom in [scrim], dark behind light content and light behind dark content, unless it's turned off.
 */
fun Modifier.lensBackground(style: LensStyle, scrim: Color = Color.Black): Modifier =
    drawBehind { drawLensBackground(style, scrim) }

private fun DrawScope.drawLensBackground(style: LensStyle, scrimColor: Color) {
    val background = style.backgroundColor
    if (background != null) {
        drawRect(background)
    } else if (style.wallpaperScrim) {
        // A faint scrim keeps status/navigation icons and labels legible over any wallpaper.
        val scrim = scrimColor.copy(alpha = 0.25f)
        val band = size.height * 0.15f
        drawRect(Brush.verticalGradient(listOf(scrim, Color.Transparent), endY = band))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, scrim), startY = size.height - band))
    }
}

private fun Offset.nonNegative() = Offset(x.coerceAtLeast(0f), y.coerceAtLeast(0f))

private fun View.hoverTick() {
    val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
    } else {
        HapticFeedbackConstants.CLOCK_TICK
    }
    performHapticFeedback(constant)
}

private fun View.confirmTick() {
    val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        HapticFeedbackConstants.CONFIRM
    } else {
        HapticFeedbackConstants.VIRTUAL_KEY
    }
    performHapticFeedback(constant)
}

/** How often a resting finger's hold is checked, as the lens grows beneath it. */
private const val HOLD_CHECK_MS = 50L

/** Size of the outline drawn around the finger when touch selection is shown. */
private val TOUCH_SELECTION_SIZE = 100.dp

/** The lens's growth spring; see [LENS_GROWTH_DAMPING_RATIO] for why it's bouncier than the preview's. */
private fun growthSpring(durationMs: Int) = lensSpring<Float>(durationMs, dampingRatio = LENS_GROWTH_DAMPING_RATIO)

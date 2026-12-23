package nickrout.lenslauncher.lens

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.apps.IconRenderer
import nickrout.lenslauncher.data.settings.IconShape
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.theme.BodyStyle
import nickrout.lenslauncher.widgets.LocalWallpaperContent
import nickrout.lenslauncher.widgets.WallpaperContent

/**
 * One app as the lens draws it, or a group of apps when it has [children]: the lens draws a group as a folder of its
 * first apps, and it opens a lens of its own. A group's [key] is its first app's, and its [icon] isn't drawn.
 */
@Stable
data class LensItem(
    val key: AppKey,
    val label: String,
    val icon: Bitmap,
    val isNew: Boolean = false,
    val children: List<LensItem>? = null,
) {
    val isGroup: Boolean get() = children != null
}

/**
 * Where an open group's panel sits, in the lens's coordinates: the whole panel ([bounds]), the group's own lens
 * inside it ([content]), its back target beside the title ([back]), and the group's icon it opens from ([anchor]).
 */
@Immutable
internal data class GroupPanel(val group: Int, val bounds: Rect, val content: Rect, val back: Rect, val anchor: Rect) {
    /** The group's lens keeps clear of everything but [content]. */
    fun insets(size: IntSize) = LensInsets(
        left = content.left,
        top = content.top,
        right = size.width - content.right,
        bottom = size.height - content.bottom,
    )
}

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

    /** The group whose panel is open, or -1. The finger then works the group's own lens. */
    var openGroup: Int by mutableIntStateOf(-1)

    /** The open (or closing) group's panel. */
    var panel: GroupPanel? by mutableStateOf(null)

    /** The panel was opened by lifting on the group, and stays open for the next touch. */
    var groupPinned: Boolean = false

    /** The finger has been inside the open panel, so leaving it goes back to the top lens. */
    var enteredPanel: Boolean = false

    /** Where the top lens was when the panel opened, so it lowers from there behind the panel. */
    var topTouch: Offset? by mutableStateOf(null)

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
 * A group (an item with children) opens by resting on it in the raised lens for [groupDelayMs]: its panel opens over
 * the lens, and the finger carries on in the group's own lens inside it, where everything works as on the top lens.
 * Dragging out of the panel (into the margin round it), or resting on its back target, goes back to the top lens. Lifting on a group opens its
 * panel and leaves it open; then a touch outside it, its back target or Back closes it.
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
    groupDelayMs: Int = LauncherSettings.DEFAULT_HOLD_DELAY_MS,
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
    // The open group's lens, and how far its panel is open.
    val groupMultiplier = remember { Animatable(0f).apply { updateBounds(lowerBound = 0f) } }
    val panelShown = remember { Animatable(0f).apply { updateBounds(lowerBound = 0f) } }
    val drawEngine = remember { LensEngine() }
    val touchEngine = remember { LensEngine() }
    val panelEngine = remember { LensEngine() }
    val folderIcons = remember { FolderIconCache() }
    val textMeasurer = rememberTextMeasurer()

    val currentItems by rememberUpdatedState(items)
    val currentStyle by rememberUpdatedState(style)
    val currentInsets by rememberUpdatedState(insets)
    val currentOnLaunch by rememberUpdatedState(onLaunch)
    val currentHoldDelayMs by rememberUpdatedState(holdDelayMs)
    val currentGroupDelayMs by rememberUpdatedState(groupDelayMs)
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

    /** The apps the finger is working: the open group's, or the top lens's. */
    fun levelItems(): List<LensItem> =
        if (state.openGroup >= 0) currentItems.getOrNull(state.openGroup)?.children.orEmpty() else currentItems

    fun levelMultiplier() = if (state.openGroup >= 0) groupMultiplier else multiplier

    /** Lays out the level the finger is working with [touch] at [progress]; returns the item under it, or -1. */
    fun computeLevel(engine: LensEngine, touch: Offset?, progress: Float): Int {
        val panel = state.panel
        return if (state.openGroup >= 0 && panel != null) {
            engine.compute(
                levelItems().size,
                state.size,
                panel.insets(state.size),
                currentIconSizePx,
                touch,
                progress,
                currentStyle,
            )
        } else {
            engine.compute(
                currentItems.size,
                state.size,
                currentInsets,
                currentIconSizePx,
                touch,
                progress,
                currentStyle,
            )
        }
    }

    /** The item under [touch] on the level the finger is working, [BACK_TARGET] for the panel's back target, or -1. */
    fun selectionAt(touch: Offset?): Int {
        val panel = state.panel
        if (state.openGroup >= 0 && panel != null && touch != null && panel.back.contains(touch)) return BACK_TARGET
        return computeLevel(touchEngine, touch, levelMultiplier().value)
    }

    fun launch(index: Int) {
        val item = levelItems().getOrNull(index) ?: return
        computeLevel(touchEngine, null, 0f)
        currentOnLaunch(item, touchEngine.rect(index))
    }

    fun openMenu(index: Int) {
        if (index < 0) return
        computeLevel(touchEngine, state.touch, levelMultiplier().value)
        state.menuAnchor = touchEngine.rect(index)
        state.menuIndex = index
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    /**
     * Opens the group at [index]: its panel opens from its icon and the top lens lowers behind it. Held open (not
     * [pinned]), the group's own lens rises under the finger straight away.
     */
    fun openGroup(index: Int, pinned: Boolean) {
        if (currentItems.getOrNull(index)?.isGroup != true) return
        // From where the group rests, so the panel opens in the same place however the lens was.
        touchEngine.compute(currentItems.size, state.size, currentInsets, currentIconSizePx, null, 0f, currentStyle)
        state.panel =
            groupPanel(index, touchEngine.rect(index), state.size, currentInsets, density)
        state.topTouch = state.touch
        state.openGroup = index
        state.groupPinned = pinned
        state.enteredPanel = false
        val duration = currentStyle.animationDurationMs
        scope.launch { panelShown.animateTo(1f, lensSpring(duration, dampingRatio = LENS_GROWTH_DAMPING_RATIO)) }
        scope.launch { multiplier.animateTo(0f, growthSpring(duration)) }
        scope.launch {
            groupMultiplier.snapTo(0f)
            if (!pinned) groupMultiplier.animateTo(1f, growthSpring(duration))
        }
        if (!pinned) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    /** Closes the open group's panel; with [resumeTop], the top lens rises under the finger again. */
    fun closeGroup(resumeTop: Boolean) {
        if (state.openGroup < 0) return
        state.openGroup = -1
        state.groupPinned = false
        state.topTouch = null
        val duration = currentStyle.animationDurationMs
        scope.launch { panelShown.animateTo(0f, lensSpring(duration)) }
        scope.launch { groupMultiplier.snapTo(0f) }
        if (resumeTop) scope.launch { multiplier.animateTo(1f, growthSpring(duration)) }
    }

    /** How long the finger rests on [index] before it opens: a group or the back target, or an app's menu. */
    fun holdDelayFor(index: Int): Int? = when {
        index == BACK_TARGET -> currentGroupDelayMs
        index < 0 -> null
        state.openGroup < 0 && currentItems.getOrNull(index)?.isGroup == true -> currentGroupDelayMs
        else -> currentHoldDelayMs
    }

    /** The finger has rested on [index] long enough: go back, open the group, or open the app's menu. */
    fun onHeld(index: Int) {
        when {
            index == BACK_TARGET -> closeGroup(resumeTop = true)
            state.openGroup < 0 && currentItems.getOrNull(index)?.isGroup == true -> openGroup(index, pinned = false)
            else -> openMenu(index)
        }
    }

    LaunchedEffect(resetKey) {
        multiplier.snapTo(0f)
        groupMultiplier.snapTo(0f)
        panelShown.snapTo(0f)
        state.touch = null
        state.moving = false
        state.hiding = false
        state.closeMenu()
        state.openGroup = -1
        state.panel = null
        state.topTouch = null
    }

    // A group that's gone (its apps changed) closes.
    LaunchedEffect(items) {
        if (state.openGroup >= 0 && items.getOrNull(state.openGroup)?.isGroup != true) closeGroup(resumeTop = false)
    }

    BackHandler(enabled = state.openGroup >= 0) { closeGroup(resumeTop = false) }

    // Loads the held app's menu as it opens.
    LaunchedEffect(state.menuIndex) {
        val item = levelItems().getOrNull(state.menuIndex) ?: return@LaunchedEffect
        state.menuEntries = currentLoadMenu(item)
    }

    // A tick as the finger moves onto each menu item.
    LaunchedEffect(Unit) {
        snapshotFlow { state.menuHover }.distinctUntilChanged().collect { if (it >= 0) view.hoverTick() }
    }

    // Hover haptics: tick each time the finger enters an icon while the lens is up.
    LaunchedEffect(Unit) {
        snapshotFlow { state.openGroup to if (state.moving) selectionAt(state.touch) else -1 }
            .distinctUntilChanged()
            .collect { (_, index) ->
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
    // In a group's panel, names are in the panel's own color, as its title is.
    val panelLabelStyle = BodyStyle.copy(color = style.groupContentColor)
    val backSymbol = rememberVectorPainter(ImageVector.vectorResource(R.drawable.ic_arrow_back))
    val titleMeasurer = rememberTextMeasurer()

    /** Draws each of [items] at its rect in [rects], groups as folders, with the new-app tag where it shows. */
    fun DrawScope.drawIcons(
        items: List<LensItem>,
        rects: FloatArray,
        style: LensStyle,
        folders: FolderIconCache,
        alpha: Float = 1f,
    ) {
        val canvas = drawContext.canvas.nativeCanvas
        val tagRadius = 3.dp.toPx()
        val tagMargin = 6.dp.toPx()
        iconPaint.alpha = (alpha * 255).roundToInt()
        for (i in items.indices) {
            val o = i * 4
            iconRect.set(rects[o], rects[o + 1], rects[o + 2], rects[o + 3])
            val icon = if (items[i].isGroup) folders.iconFor(items[i], style) else items[i].icon
            canvas.drawBitmap(icon, null, iconRect, iconPaint)
            if (style.showNewAppTag && items[i].isNew) {
                val center = Offset(iconRect.centerX(), iconRect.bottom + tagMargin)
                drawCircle(Color(0x80000000), tagRadius, center + Offset(1f, 1f) * density.density, alpha = alpha)
                drawCircle(style.highlightColor, tagRadius, center, alpha = alpha)
            }
        }
        iconPaint.alpha = 255
    }

    fun DrawScope.drawTouchSelection(touch: Offset, progress: Float) {
        val half = touchSelectionSizePx / 2f
        translate(touch.x - half, touch.y - half) {
            drawPath(
                touchSelectionPath,
                color = style.highlightColor.copy(alpha = progress.coerceIn(0f, 1f)),
                style = Stroke(width = 3.dp.toPx()),
            )
        }
    }

    /** Draws [label] above the item at [index] in [rects], kept on screen. */
    fun DrawScope.drawLabel(label: String, rects: FloatArray, index: Int, textStyle: TextStyle, alpha: Float) {
        val layout = textMeasurer.measure(label, textStyle)
        val o = index * 4
        val centerX = (rects[o] + rects[o + 2]) / 2f
        val x = (centerX - layout.size.width / 2f).coerceIn(0f, (size.width - layout.size.width).coerceAtLeast(0f))
        val y = (rects[o + 1] - 8.dp.toPx() - layout.size.height).coerceAtLeast(0f)
        drawText(layout, topLeft = Offset(x, y), alpha = alpha.coerceIn(0f, 1f))
    }

    /** The panel's back symbol and, beside it, the group's name. */
    fun DrawScope.drawPanelHeader(panel: GroupPanel, title: String, back: VectorPainter, color: Color) {
        val symbol = 24.dp.toPx()
        translate(panel.back.center.x - symbol / 2, panel.back.center.y - symbol / 2) {
            with(back) { draw(Size(symbol, symbol), colorFilter = ColorFilter.tint(color)) }
        }
        val layout = titleMeasurer.measure(
            title,
            BodyStyle.copy(color = color),
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
            constraints = Constraints(
                maxWidth = (
                    panel.bounds.right - panel.back.right - panel.back.left +
                        panel.bounds.left
                    ).roundToInt().coerceAtLeast(0),
            ),
        )
        drawText(layout, topLeft = Offset(panel.back.right, panel.back.center.y - layout.size.height / 2f))
    }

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
                        val pinnedPanel = state.panel?.takeIf { state.openGroup >= 0 && state.groupPinned }
                        if (pinnedPanel != null &&
                            (!pinnedPanel.bounds.contains(origin) || pinnedPanel.back.contains(origin))
                        ) {
                            // A touch outside an open panel, or on its back target, closes it as it lifts.
                            do {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                            } while (event.changes.any { it.pressed })
                            closeGroup(resumeTop = false)
                            return@awaitEachGesture
                        }
                        state.enteredPanel = pinnedPanel != null
                        state.touch = origin
                        state.moving = false
                        var released = false
                        var releasedAt = origin
                        // What the finger rests on in the raised lens, where, and for how long, to open it: a group,
                        // the panel's back target, or an app's menu. The time is added up from the checks and
                        // events, so it follows the frame clock in tests.
                        var holdIndex = -1
                        var holdOrigin = origin
                        var held = 0L
                        // Two fingers that landed together: a swipe, or a drag of home's pages.
                        var twoFingers: TwoFingerGesture? = null
                        try {
                            while (true) {
                                val holding = state.moving && state.menuIndex < 0
                                // A resting finger sends no events, yet the lens keeps growing under it and the hold
                                // keeps running, so the wait is timed out to check on both.
                                val event = if (holding) {
                                    withTimeoutOrNull(HOLD_CHECK_MS) { awaitPointerEvent() }
                                } else {
                                    awaitPointerEvent()
                                }
                                if (event == null) {
                                    val index = selectionAt(state.touch)
                                    if (index != holdIndex) {
                                        holdIndex = index
                                        held = 0L
                                    } else {
                                        held += HOLD_CHECK_MS
                                        val delay = holdDelayFor(index)
                                        if (delay != null && held >= delay) {
                                            onHeld(index)
                                            holdIndex = -1
                                            held = 0L
                                        }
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
                                        closeGroup(resumeTop = false)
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
                                    val level = levelMultiplier()
                                    scope.launch { level.animateTo(1f, growthSpring(currentStyle.animationDurationMs)) }
                                }
                                if (state.moving) {
                                    state.touch = position
                                    change.consume()
                                    val panel = state.panel
                                    if (state.openGroup >= 0 && panel != null) {
                                        // Out of the panel, once in it, is back to the top lens under the finger:
                                        // into the margin round it, as it covers the lens.
                                        if (panel.bounds.contains(position)) {
                                            state.enteredPanel = true
                                        } else if (state.enteredPanel) {
                                            closeGroup(resumeTop = true)
                                        }
                                    }
                                    val index = selectionAt(position)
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
                            val inGroup = state.openGroup >= 0
                            var selected = when {
                                !released || entry != null -> -1
                                menuIndex >= 0 -> if (onHeldApp) menuIndex else -1
                                else -> selectionAt(state.touch)
                            }
                            if (selected == BACK_TARGET) {
                                closeGroup(resumeTop = false)
                                selected = -1
                            }
                            // Lifting on a group opens it, and it stays open for the next touch.
                            val group = selected.takeIf { !inGroup && currentItems.getOrNull(it)?.isGroup == true }
                            if (group != null) selected = -1
                            // Lifting in a panel without launching leaves it open for the next touch.
                            if (inGroup && selected < 0) state.groupPinned = true
                            if (selected >= 0 && currentStyle.hapticOnLaunch) view.confirmTick()
                            fun finish() {
                                if (selected >= 0) launch(selected)
                                if (selected >= 0 && inGroup) closeGroup(resumeTop = false)
                                if (group != null) openGroup(group, pinned = true)
                            }
                            if (state.moving) {
                                state.hiding = true
                                val level = levelMultiplier()
                                scope.launch {
                                    level.animateTo(0f, growthSpring(currentStyle.animationDurationMs))
                                    state.touch = null
                                    state.moving = false
                                    state.hiding = false
                                    finish()
                                }
                            } else {
                                state.touch = null
                                finish()
                            }
                        }
                    }
                },
        ) {
            if (drawBackground) drawLensBackground(style, scrim)
            val inGroup = state.openGroup >= 0
            val touch = if (inGroup) state.topTouch else state.touch
            val m = multiplier.value
            val selected = drawEngine.compute(items.size, state.size, insets, iconSizePx, touch, m, style)
            drawIcons(items, drawEngine.rects, style, folderIcons)
            if (style.showTouchSelection && touch != null && m > 0f) drawTouchSelection(touch, m)
            if (style.showNameOnHover && state.moving && !inGroup && selected >= 0 && m > 0f && state.menuIndex < 0) {
                drawLabel(items[selected].label, drawEngine.rects, selected, labelStyle, m)
            }
            val panel = state.panel
            val shown = panelShown.value
            val group = panel?.let { items.getOrNull(it.group) }?.takeIf { it.isGroup }
            if (panel != null && group != null && shown > 0f) {
                val open = shown.coerceAtMost(1f)
                drawRect(Color.Black.copy(alpha = PANEL_SCRIM_ALPHA * open))
                // The panel grows from the group's icon, as a Pixel Launcher folder opens.
                val scale = PANEL_START_SCALE + (1f - PANEL_START_SCALE) * shown
                withTransform({ scale(scale, scale, panel.anchor.center) }) {
                    val corner = CornerRadius(PANEL_CORNER.toPx())
                    drawRoundRect(
                        style.groupColor.copy(alpha = open),
                        panel.bounds.topLeft,
                        panel.bounds.size,
                        corner,
                    )
                    drawPanelHeader(panel, group.label, backSymbol, style.groupContentColor.copy(alpha = open))
                    val children = group.children.orEmpty()
                    val groupTouch = if (inGroup) state.touch else null
                    val gm = groupMultiplier.value
                    val hovered = panelEngine.compute(
                        children.size,
                        state.size,
                        panel.insets(state.size),
                        iconSizePx,
                        groupTouch,
                        gm,
                        style,
                    )
                    // The group's lens stays below the header, so the title and back target always show.
                    val lensArea = Rect(panel.bounds.left, panel.content.top, panel.bounds.right, panel.bounds.bottom)
                    val clip = Path().apply {
                        addRoundRect(
                            RoundRect(
                                lensArea,
                                topLeft = CornerRadius.Zero,
                                topRight = CornerRadius.Zero,
                                bottomRight = corner,
                                bottomLeft = corner,
                            ),
                        )
                    }
                    clipPath(clip) {
                        drawIcons(children, panelEngine.rects, style, folderIcons, alpha = open)
                        if (style.showTouchSelection && groupTouch != null &&
                            gm > 0f
                        ) {
                            drawTouchSelection(groupTouch, gm)
                        }
                    }
                    if (style.showNameOnHover && state.moving && inGroup && hovered >= 0 && gm > 0f &&
                        state.menuIndex < 0
                    ) {
                        drawLabel(children[hovered].label, panelEngine.rects, hovered, panelLabelStyle, gm)
                    }
                }
            }
        }

        if (rememberTouchExplorationEnabled()) {
            val panel = state.panel
            val group = items.getOrNull(state.openGroup)?.takeIf { it.isGroup }
            if (group != null && panel != null) {
                // An open group's apps, and its back target; the lens behind it isn't showing.
                AccessibleAppTargets(
                    group.children.orEmpty(),
                    style,
                    panel.insets(state.size),
                    iconSizePx,
                    state.size,
                    onClick = { index ->
                        launch(index)
                        closeGroup(resumeTop = false)
                    },
                    onOpenGroup = {},
                    loadMenu = if (holdDelayMs != null) loadMenu else null,
                )
                PanelBackTarget(panel) { closeGroup(resumeTop = false) }
            } else {
                AccessibleAppTargets(
                    items,
                    style,
                    insets,
                    iconSizePx,
                    state.size,
                    onClick = ::launch,
                    onOpenGroup = { openGroup(it, pinned = true) },
                    loadMenu = if (holdDelayMs != null) loadMenu else null,
                )
            }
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
    onOpenGroup: (Int) -> Unit,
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
    val openGroupLabel = stringResource(R.string.open_group)
    items.forEachIndexed { index, item ->
        val rect = engine.rect(index)
        Box(
            Modifier
                .offset { IntOffset(rect.left.roundToInt(), rect.top.roundToInt()) }
                .size(iconSizeDp)
                .semantics { contentDescription = item.label }
                // Holding on the lens opens an app's menu; a screen reader's long-press does here instead. A group
                // opens with a click.
                .combinedClickable(
                    role = Role.Button,
                    onClickLabel = if (item.isGroup) openGroupLabel else null,
                    onLongClickLabel = if (loadMenu != null && !item.isGroup) menuLabel else null,
                    onLongClick = loadMenu?.takeIf { !item.isGroup }?.let { load ->
                        { scope.launch { menu = item.key to load(item) } }
                    },
                ) { if (item.isGroup) onOpenGroup(index) else onClick(index) },
        ) {
            val open = menu?.takeIf { it.first == item.key }
            LensAppMenuDropdown(open?.second.orEmpty(), expanded = open != null, onDismiss = { menu = null })
        }
    }
}

/** The open panel's back target, for a screen reader, over where it's drawn. */
@Composable
private fun PanelBackTarget(panel: GroupPanel, onClick: () -> Unit) {
    val density = LocalDensity.current
    val back = panel.back
    val label = stringResource(R.string.close_group)
    Box(
        Modifier
            .offset { IntOffset(back.left.roundToInt(), back.top.roundToInt()) }
            .size(with(density) { back.width.toDp() }, with(density) { back.height.toDp() })
            .semantics { contentDescription = label }
            .clickable(role = Role.Button, onClick = onClick),
    )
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

/**
 * Where a group's panel opens: over the whole lens, inside its [insets] and the same margin on every side, so the
 * group's own lens has as much room to magnify as it can. It grows from the group's icon, [anchor].
 */
internal fun groupPanel(group: Int, anchor: Rect, size: IntSize, insets: LensInsets, density: Density): GroupPanel =
    with(density) {
        val margin = PANEL_MARGIN.toPx()
        val padding = PANEL_PADDING.toPx()
        val header = PANEL_HEADER.toPx()
        val bounds = Rect(
            insets.left + margin,
            insets.top + margin,
            size.width - insets.right - margin,
            size.height - insets.bottom - margin,
        )
        val target = PANEL_BACK_TARGET.toPx()
        val backInset = (header - target) / 2
        GroupPanel(
            group = group,
            bounds = bounds,
            content = Rect(bounds.left + padding, bounds.top + header, bounds.right - padding, bounds.bottom - padding),
            back = Rect(
                bounds.left + backInset,
                bounds.top + backInset,
                bounds.left + backInset + target,
                bounds.top + backInset + target,
            ),
            anchor = anchor,
        )
    }

/**
 * Group icons, rendered as folders of their first apps' icons and kept while the apps, color and shape they show are
 * the same.
 */
internal class FolderIconCache {
    private data class Key(val previews: List<Bitmap>, val color: Int, val shape: IconShape)

    private val icons = LinkedHashMap<Key, Bitmap>()

    fun iconFor(group: LensItem, style: LensStyle): Bitmap {
        val previews = group.children.orEmpty().take(FOLDER_PREVIEWS).map { it.icon }
        val key = Key(previews, style.groupColor.toArgb(), style.iconShape)
        return icons.getOrPut(key) {
            if (icons.size >= MAX_FOLDER_ICONS) icons.remove(icons.keys.first())
            val size = previews.firstOrNull()?.width ?: group.icon.width
            IconRenderer.renderFolder(previews, size, style.iconShape, key.color)
        }
    }

    private companion object {
        const val FOLDER_PREVIEWS = 4
        const val MAX_FOLDER_ICONS = 200
    }
}

/** [LensGrid]'s selection for the open panel's back target. */
private const val BACK_TARGET = -2

private const val PANEL_SCRIM_ALPHA = 0.32f

/** How big a panel starts as it grows from its group's icon. */
private const val PANEL_START_SCALE = 0.4f
private val PANEL_CORNER = 28.dp
private val PANEL_MARGIN = 16.dp
private val PANEL_PADDING = 16.dp
private val PANEL_HEADER = 64.dp
private val PANEL_BACK_TARGET = 48.dp

/** How often a resting finger's hold is checked, as the lens grows beneath it. */
private const val HOLD_CHECK_MS = 50L

/** Size of the outline drawn around the finger when touch selection is shown. */
private val TOUCH_SELECTION_SIZE = 100.dp

/** The lens's growth spring; see [LENS_GROWTH_DAMPING_RATIO] for why it's bouncier than the preview's. */
private fun growthSpring(durationMs: Int) = lensSpring<Float>(durationMs, dampingRatio = LENS_GROWTH_DAMPING_RATIO)

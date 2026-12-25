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
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.apps.IconRenderer
import nickrout.lenslauncher.data.settings.IconShape
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.data.settings.LensNames
import nickrout.lenslauncher.settings.components.MenuShape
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
    /** How many notifications it has: a group, all its apps'. */
    val notifications: Int = 0,
) {
    val isGroup: Boolean get() = children != null
}

/**
 * Where an open group's panel sits, in the lens's coordinates: the whole panel ([bounds]), its back target beside the
 * title ([back]), and the group's icon it opens from ([anchor]). Its apps sit in a grid, as in a Pixel Launcher
 * folder: each in a [cells] rect, which a finger selects it in, its icon at the top of it ([icons]) and its name below.
 */
@Immutable
internal data class GroupPanel(
    val group: Int,
    val bounds: Rect,
    val back: Rect,
    val anchor: Rect,
    val cells: List<Rect>,
    val icons: List<Rect>,
) {
    /** The app whose cell holds [point], or -1. */
    fun cellAt(point: Offset): Int = cells.indexOfFirst { it.contains(point) }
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

    /** Where the finger was as it held a group open, until it moves on from there; null otherwise. */
    var openedAt: Offset? = null

    /** Where the top lens was when the panel opened, so it lowers from there behind the panel. */
    var topTouch: Offset? by mutableStateOf(null)

    /**
     * Once the app menu has closed by moving away, where the finger is, and how far from it the lens still is, while
     * the lens catches up with it; else null.
     */
    var finger: Offset? = null
    var lensOffset: Offset? = null
    var catchUp: Job? = null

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
    /** An app's icon at a size in pixels, for icons the lens magnifies past their own; null draws them stretched. */
    renderIcon: (suspend (AppKey, Int) -> Bitmap?)? = null,
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val state = remember { LensGestureState() }
    // How far the lens is shown, by how far it visibly moves icons (see LensEngine.compute), so the preview's spring
    // looks the same here. Lower bound 0: the spring overshoots above 1 (the bounce) but must not go below 0, which
    // would invert the lens. Lowering stops as soon as it reaches 0, so the app launches without waiting to settle.
    val multiplier = remember { Animatable(0f).apply { updateBounds(lowerBound = 0f) } }
    // How far the open group's panel is open, and how far each of its apps has grown under the finger.
    val panelShown = remember { Animatable(0f).apply { updateBounds(lowerBound = 0f) } }
    val growth = remember { mutableStateMapOf<Int, Animatable<Float, AnimationVector1D>>() }
    val drawEngine = remember { LensEngine() }
    val restEngine = remember { LensEngine() }
    val touchEngine = remember { LensEngine() }
    val folderIcons = remember { FolderIconCache() }
    val currentRenderIcon by rememberUpdatedState(renderIcon)
    val sharpIcons = remember(renderIcon != null) {
        if (renderIcon !=
            null
        ) {
            SharpIcons(scope, render = { key, sizePx -> currentRenderIcon?.invoke(key, sizePx) })
        } else {
            null
        }
    }
    DisposableEffect(sharpIcons) { onDispose { sharpIcons?.clear() } }
    val textMeasurer = rememberTextMeasurer()
    // The settings body style (Google Sans Flex, 18sp), white with a soft shadow to read over any wallpaper.
    val labelStyle = BodyStyle.copy(
        color = Color.White,
        shadow = Shadow(
            color = Color(0x80000000),
            offset = Offset(1f, 1f) * density.density,
            blurRadius = density.density,
        ),
    )
    // Names always on the lens: the hover label's style, at the size of the names in an open group, centered.
    val nameStyle = labelStyle.copy(
        fontSize = PANEL_LABEL_SIZE,
        lineHeight = PANEL_LABEL_LINE_HEIGHT,
        textAlign = TextAlign.Center,
    )
    // Names on the lens, measured once each (by name and width) rather than on every frame.
    val nameImages = remember(nameStyle, density) { HashMap<Pair<String, Int>, NameImage>() }
    // Notification counts' numbers, drawn once each into a bitmap, large, and scaled down to each badge.
    val notificationTexts = remember(density) { HashMap<Pair<String, Color>, Bitmap>() }
    val badgeRect = remember { RectF() }
    var namePitch: Pair<NamePitchKey, Float>? = null
    var lastNameImage: NameImage? = null
    val nameRect = remember { RectF() }
    val nameHit = remember { RectF() }
    val layoutDirection = LocalLayoutDirection.current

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

    /** The open group's panel, or null on the top lens. */
    fun openPanel(): GroupPanel? = state.panel?.takeIf { state.openGroup >= 0 }

    /** [count] as a notification badge's number in [color], "99+" past 99, cropped to its text. */
    fun notificationText(count: Int, color: Color): Bitmap {
        val text = if (count > MAX_NOTIFICATION_COUNT) "$MAX_NOTIFICATION_COUNT+" else count.toString()
        return notificationTexts.getOrPut(text to color) {
            val layout = textMeasurer.measure(
                text,
                BodyStyle.copy(color = color, fontSize = NOTIFICATION_TEXT_SIZE, lineHeight = NOTIFICATION_TEXT_SIZE),
                maxLines = 1,
            )
            // Cropped to the line's own extent, from its top to its baseline's depth, so it centers in the pill.
            val left = layout.getLineLeft(0)
            val width = ceil(layout.getLineRight(0) - left).toInt().coerceAtLeast(1)
            val height = layout.size.height.coerceAtLeast(1)
            val image = ImageBitmap(width, height)
            CanvasDrawScope().draw(
                density,
                layoutDirection,
                androidx.compose.ui.graphics.Canvas(image),
                Size(width.toFloat(), height.toFloat()),
            ) { drawText(layout, topLeft = Offset(-left, 0f)) }
            image.asAndroidBitmap().apply {
                setHasMipMap(true)
                prepareToDraw()
            }
        }
    }

    /**
     * [label] as a name on the lens, [width] wide, drawn once into a bitmap at its largest size, shadow and all, and
     * cropped to its text, so the lens draws names as it draws icons rather than laying out text every frame.
     */
    fun nameImage(label: String, width: Int): NameImage = nameImages.getOrPut(label to width) {
        if (nameImages.size >= MAX_NAME_IMAGES) nameImages.clear()
        val layout = textMeasurer.measure(
            label,
            nameStyle,
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
            constraints = Constraints.fixedWidth(width),
        )
        val pad = with(density) { NAME_SHADOW_ROOM.toPx() }
        val left = (layout.getLineLeft(0) - pad).coerceAtLeast(0f)
        val right = (layout.getLineRight(0) + pad).coerceAtMost(width.toFloat())
        val textWidth = (right - left).coerceAtLeast(1f)
        val height = layout.size.height.toFloat()
        val image = ImageBitmap(ceil(textWidth * NAME_MAX_GROWTH).toInt(), ceil(height * NAME_MAX_GROWTH).toInt())
        CanvasDrawScope().draw(
            density,
            layoutDirection,
            androidx.compose.ui.graphics.Canvas(image),
            Size(image.width.toFloat(), image.height.toFloat()),
        ) {
            scale(NAME_MAX_GROWTH, pivot = Offset.Zero) { drawText(layout, topLeft = Offset(-left, 0f)) }
        }
        val bitmap = image.asAndroidBitmap().apply {
            setHasMipMap(true)
            prepareToDraw()
        }
        NameImage(bitmap, left, textWidth, height)
    }

    /**
     * Where [item]'s name goes beneath its icon (item [index] of [rects]), if it always shows ([LensStyle.lensNames]):
     * as wide as the grid's columns are at rest ([pitch]), and growing with its icon as the lens magnifies it, up to
     * [LENS_NAME_MAX_SIZE].
     */
    fun placeName(
        item: LensItem,
        index: Int,
        rects: FloatArray,
        style: LensStyle,
        pitch: Float,
        into: RectF,
    ): Boolean {
        if (style.lensNames == LensNames.NONE || (style.lensNames == LensNames.GROUPS && !item.isGroup)) return false
        val width = with(density) { (pitch - 2 * PANEL_LABEL_INSET.toPx()) }.roundToInt().coerceAtLeast(1)
        val image = nameImage(item.label, width)
        val o = index * 4
        val grown = ((rects[o + 2] - rects[o]) / currentIconSizePx).coerceIn(1f, NAME_MAX_GROWTH)
        val center = (rects[o] + rects[o + 2]) / 2
        val top = rects[o + 3] + with(density) { LENS_NAME_GAP.toPx() } * grown
        // As the name would be drawn across the column and grown about its top middle, cropped to its own text.
        val left = center + (image.left - width / 2f) * grown
        into.set(left, top, left + image.width * grown, top + image.height * grown)
        lastNameImage = image
        return true
    }

    /**
     * How far apart the grid's columns are at rest, which is as wide as a name on the lens can be: worked out again
     * only when the grid changes.
     */
    fun namePitch(): Float {
        val key = NamePitchKey(currentItems.size, state.size, currentInsets, currentIconSizePx)
        namePitch?.takeIf { it.first == key }?.let { return it.second }
        restEngine.compute(currentItems.size, state.size, currentInsets, currentIconSizePx, null, 0f, currentStyle)
        val pitch = if (currentItems.size > 1 && restEngine.rect(1).top == restEngine.rect(0).top) {
            restEngine.rect(1).center.x - restEngine.rect(0).center.x
        } else {
            state.size.width.toFloat()
        }
        namePitch = key to pitch
        return pitch
    }

    /** The item under [touch] on the level the finger is working, [BACK_TARGET] for the panel's back target, or -1. */
    fun selectionAt(touch: Offset?): Int {
        val panel = openPanel()
        if (panel != null) {
            return when {
                touch == null -> -1
                panel.back.contains(touch) -> BACK_TARGET
                else -> panel.cellAt(touch)
            }
        }
        val onIcon = touchEngine.compute(
            currentItems.size,
            state.size,
            currentInsets,
            currentIconSizePx,
            touch,
            multiplier.value,
            currentStyle,
        )
        if (onIcon >= 0 || touch == null || currentStyle.lensNames == LensNames.NONE) return onIcon
        // A name that shows beneath its icon counts as the icon, where the touch is on no icon at all: so it's more to
        // touch, but never takes a touch from a neighbor's icon in a dense grid.
        val pitch = namePitch()
        val rects = touchEngine.rects
        return currentItems.indices.firstOrNull { i ->
            placeName(currentItems[i], i, rects, currentStyle, pitch, nameHit) && nameHit.contains(touch.x, touch.y)
        } ?: -1
    }

    fun launch(index: Int) {
        val item = levelItems().getOrNull(index) ?: return
        val rect = openPanel()?.icons?.getOrNull(index) ?: run {
            touchEngine.compute(currentItems.size, state.size, currentInsets, currentIconSizePx, null, 0f, currentStyle)
            touchEngine.rect(index)
        }
        currentOnLaunch(item, rect)
    }

    /**
     * The app menu closed as the finger moved away to [finger]. Rather than jump there from the held app, the lens
     * moves with the finger at once ([followFinger]) and closes the distance left to it quickly, in about the time
     * the menu takes to shrink away, so it lands on the next app rather than skipping past it.
     */
    fun catchUpAfterMenu(finger: Offset) {
        state.finger = finger
        state.lensOffset = (state.touch ?: finger) - finger
        state.catchUp?.cancel()
        state.catchUp = scope.launch {
            var last = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val offset = state.lensOffset ?: break
                val left = offset * exp(-(now - last) / NANOS_PER_MS / CATCH_UP_TIME_MS)
                last = now
                if (left.getDistance() < 1f) break
                state.lensOffset = left
                state.finger?.let { state.touch = it + left }
            }
            state.finger?.let { state.touch = it }
            state.finger = null
            state.lensOffset = null
        }
    }

    /** The finger moved to [position]: the lens goes with it, still the distance it has left to catch up. */
    fun followFinger(position: Offset) {
        val offset = state.lensOffset
        if (state.finger == null || offset == null) {
            state.touch = position
            return
        }
        state.finger = position
        state.touch = position + offset
    }

    fun openMenu(index: Int) {
        if (index < 0) return
        state.menuAnchor = openPanel()?.cells?.getOrNull(index) ?: run {
            selectionAt(state.touch)
            touchEngine.rect(index)
        }
        state.menuIndex = index
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    /**
     * Opens the group at [index]: its panel opens from its icon and the top lens lowers behind it. Held open (not
     * [pinned]), the finger goes on to choose an app in it.
     */
    fun openGroup(index: Int, pinned: Boolean) {
        if (currentItems.getOrNull(index)?.isGroup != true) return
        // From where the group rests, so the panel opens in the same place however the lens was.
        touchEngine.compute(currentItems.size, state.size, currentInsets, currentIconSizePx, null, 0f, currentStyle)
        val count = currentItems[index].children.orEmpty().size
        state.panel = groupPanel(index, count, touchEngine.rect(index), state.size, currentInsets, density)
        state.topTouch = state.touch
        state.openGroup = index
        state.groupPinned = pinned
        state.enteredPanel = false
        state.openedAt = if (pinned) null else state.touch
        val duration = currentStyle.animationDurationMs
        scope.launch { panelShown.animateTo(1f, lensSpring(duration, dampingRatio = LENS_GROWTH_DAMPING_RATIO)) }
        scope.launch { multiplier.animateTo(0f, growthSpring(duration)) }
        if (!pinned) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    /** Closes the open group's panel; with [resumeTop], the top lens rises under the finger again. */
    fun closeGroup(resumeTop: Boolean) {
        if (state.openGroup < 0) return
        state.openGroup = -1
        state.groupPinned = false
        state.topTouch = null
        state.openedAt = null
        val duration = currentStyle.animationDurationMs
        scope.launch { panelShown.animateTo(0f, lensSpring(duration)) }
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

    // Compose pauses animations while home is hidden, so one still running as an app opens (a group's panel closing
    // behind it, its app shrinking back) would play out as home shows again, a flash of the group. It ends now.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        scope.launch {
            panelShown.snapTo(if (state.openGroup >= 0) 1f else 0f)
            growth.values.forEach { it.snapTo(it.targetValue) }
        }
    }

    LaunchedEffect(resetKey) {
        multiplier.snapTo(0f)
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

    // In an open group, the app under the finger grows a little, and shrinks back as the finger moves on.
    LaunchedEffect(Unit) {
        snapshotFlow {
            val held = state.menuIndex.takeIf { it >= 0 && state.openGroup >= 0 }
            held ?: if (state.moving && state.openGroup >= 0) selectionAt(state.touch) else -1
        }
            .distinctUntilChanged()
            .collect { hovered ->
                val spec = lensSpring<Float>(currentStyle.animationDurationMs, dampingRatio = LENS_DAMPING_RATIO)
                if (hovered >= 0) {
                    val grow = growth.getOrPut(hovered) { Animatable(0f) }
                    launch { grow.animateTo(1f, spec) }
                }
                growth.forEach { (index, grow) -> if (index != hovered) launch { grow.animateTo(0f, spec) } }
            }
    }

    val iconPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG) }
    val iconRect = remember { RectF() }
    // In a group's panel, every app's name shows beneath it, smaller to fit, in the menu's text color as its title is.
    val panelLabelStyle = BodyStyle.copy(
        fontSize = PANEL_LABEL_SIZE,
        lineHeight = PANEL_LABEL_LINE_HEIGHT,
        textAlign = TextAlign.Center,
    )
    val backSymbol = rememberVectorPainter(ImageVector.vectorResource(R.drawable.ic_arrow_back))
    val titleMeasurer = rememberTextMeasurer()

    /** What to draw for [item], drawn [drawnPx] across: its icon, or its folder icon, sharpened where it's magnified. */
    fun iconFor(item: LensItem, drawnPx: Float, style: LensStyle, folders: FolderIconCache): Bitmap {
        val base = if (item.isGroup) folders.iconFor(item, style) else item.icon
        return sharpIcons?.iconFor(item, base, drawnPx, style) ?: base
    }

    /**
     * [item]'s notification dot or count, over its [icon] drawn at [rect], where it has notifications and they show:
     * on the icon shape's outline at its top right, as Pixel Launcher places its dot, and sized with the icon. A dot is
     * a circle in the highlight color; a count is a pill of it with the number on it, reaching past the icon's edge as
     * iOS's badge does, wider for more digits.
     */
    fun DrawScope.drawNotifications(item: LensItem, icon: Bitmap, rect: RectF, style: LensStyle, alpha: Float) {
        if (style.notificationIndicator == NotificationIndicator.NONE || item.notifications <= 0) return
        // The shape sits inside the icon's bitmap, inset by room for its shadow.
        val inset = rect.width() * IconRenderer.shadowInset(icon.width) / icon.width
        val shape = rect.width() - 2 * inset
        val point = IconRenderer.topRightPoint(style.iconShape)
        val anchor = Offset(rect.left + inset + point.x * shape, rect.top + inset + point.y * shape)
        val shadow = Color(NOTIFICATION_SHADOW)
        val lift = Offset(0f, shape * NOTIFICATION_SHADOW_OFFSET)
        if (style.notificationIndicator == NotificationIndicator.DOTS) {
            // Never smaller than the new-app tag, however small the icon.
            val radius = maxOf(shape * NOTIFICATION_DOT_SIZE, 2 * NEW_APP_TAG_RADIUS.toPx()) / 2
            drawCircle(shadow, radius, anchor + lift, alpha = alpha)
            drawCircle(style.highlightColor, radius, anchor, alpha = alpha)
            return
        }
        // Never too small for its number to be read, however small the icon.
        val height = maxOf(shape * NOTIFICATION_BADGE_SIZE, MIN_COUNT_HEIGHT.toPx())
        val text = notificationText(item.notifications, style.notificationTextColor)
        val textHeight = height * NOTIFICATION_TEXT_SHARE
        val textWidth = text.width * textHeight / text.height
        val width = maxOf(height, textWidth + height * NOTIFICATION_TEXT_PADDING)
        // Pushed out past the corner, and growing inward from the right as digits are added.
        val center = anchor + Offset(height * NOTIFICATION_BADGE_OUTSET, -height * NOTIFICATION_BADGE_OUTSET)
        val right = center.x + height / 2
        val pill = androidx.compose.ui.geometry.Rect(right - width, center.y - height / 2, right, center.y + height / 2)
        val corner = androidx.compose.ui.geometry.CornerRadius(height / 2)
        drawRoundRect(shadow, pill.topLeft + lift, pill.size, corner, alpha = alpha)
        drawRoundRect(style.highlightColor, pill.topLeft, pill.size, corner, alpha = alpha)
        badgeRect.set(
            pill.center.x - textWidth / 2,
            pill.center.y - textHeight / 2,
            pill.center.x + textWidth / 2,
            pill.center.y + textHeight / 2,
        )
        iconPaint.alpha = (alpha * 255).roundToInt()
        drawContext.canvas.nativeCanvas.drawBitmap(text, null, badgeRect, iconPaint)
    }

    /** Draws each of [items] at its rect in [rects], groups as folders, with the new-app tag where it shows. */
    fun DrawScope.drawIcons(
        items: List<LensItem>,
        rects: FloatArray,
        style: LensStyle,
        folders: FolderIconCache,
        alpha: Float = 1f,
    ) {
        val canvas = drawContext.canvas.nativeCanvas
        val tagRadius = NEW_APP_TAG_RADIUS.toPx()
        val tagMargin = 6.dp.toPx()
        iconPaint.alpha = (alpha * 255).roundToInt()
        for (i in items.indices) {
            val o = i * 4
            iconRect.set(rects[o], rects[o + 1], rects[o + 2], rects[o + 3])
            val icon = iconFor(items[i], iconRect.width(), style, folders)
            canvas.drawBitmap(icon, null, iconRect, iconPaint)
            drawNotifications(items[i], icon, iconRect, style, alpha)
            if (style.showNewAppTag && items[i].isNew) {
                val center = Offset(iconRect.centerX(), iconRect.bottom + tagMargin)
                drawCircle(Color(0x80000000), tagRadius, center + Offset(1f, 1f) * density.density, alpha = alpha)
                drawCircle(style.highlightColor, tagRadius, center, alpha = alpha)
            }
        }
        iconPaint.alpha = 255
    }

    /** Draws the names of those of [items] that always show them, beneath their icons at [rects] ([placeName]). */
    fun DrawScope.drawNames(items: List<LensItem>, rects: FloatArray, style: LensStyle, pitch: Float, alpha: Float) {
        val canvas = drawContext.canvas.nativeCanvas
        iconPaint.alpha = (alpha * 255).roundToInt()
        for (i in items.indices) {
            if (!placeName(items[i], i, rects, style, pitch, nameRect)) continue
            canvas.drawBitmap(lastNameImage!!.bitmap, null, nameRect, iconPaint)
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

    /** An open group's apps in its grid, each with its name beneath it, the one under the finger grown a little. */
    fun DrawScope.drawGroupApps(apps: List<LensItem>, panel: GroupPanel, style: LensStyle, labelColor: Color) {
        val canvas = drawContext.canvas.nativeCanvas
        val labelGap = PANEL_LABEL_GAP.toPx()
        val labelInset = PANEL_LABEL_INSET.toPx()
        apps.forEachIndexed { i, app ->
            val icon = panel.icons.getOrNull(i) ?: return@forEachIndexed
            val cell = panel.cells[i]
            val scale = 1f + PANEL_HOVER_GROWTH * (growth[i]?.value ?: 0f)
            val half = icon.width * scale / 2
            iconRect.set(icon.center.x - half, icon.center.y - half, icon.center.x + half, icon.center.y + half)
            val drawn = iconFor(app, iconRect.width(), style, folderIcons)
            canvas.drawBitmap(drawn, null, iconRect, iconPaint)
            drawNotifications(app, drawn, iconRect, style, alpha = 1f)
            val layout = textMeasurer.measure(
                app.label,
                panelLabelStyle.copy(color = labelColor),
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                constraints = Constraints.fixedWidth((cell.width - 2 * labelInset).roundToInt().coerceAtLeast(0)),
            )
            drawText(layout, topLeft = Offset(cell.left + labelInset, icon.bottom + labelGap))
        }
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
                                    if (state.openedAt != null) {
                                        // A group has just opened under the resting finger: it must move on before
                                        // resting counts again, or it'd open the app it happens to be over.
                                        holdIndex = -1
                                        held = 0L
                                    } else if (index != holdIndex) {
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
                                    val items = state.menuItems.mapValues { (_, item) ->
                                        if (box != null && item.isAttached) box.localBoundingBoxOf(item) else null
                                    }
                                    val menu = items.values.filterNotNull()
                                    // Moving out of both the held app and its menu closes the menu, and the lens
                                    // follows the finger again, as it does out of a group's panel. Until the menu is
                                    // laid out, there's nothing to move out of.
                                    val within = menu.isEmpty() || withinMenu(
                                        position,
                                        state.menuAnchor,
                                        menu,
                                        MENU_EDGE.toPx(),
                                        viewConfiguration.touchSlop,
                                    )
                                    if (within) {
                                        state.menuHover = items.entries.firstOrNull { (_, bounds) ->
                                            bounds?.contains(position) == true
                                        }?.key ?: -1
                                        change.consume()
                                        continue
                                    }
                                    state.closeMenu()
                                    holdIndex = -1
                                    held = 0L
                                    catchUpAfterMenu(position)
                                    change.consume()
                                    continue
                                }
                                if (!state.moving && (position - origin).getDistance() > viewConfiguration.touchSlop) {
                                    state.moving = true
                                    // In an open group the apps stay in their grid; only the top lens rises.
                                    if (state.openGroup < 0) {
                                        scope.launch {
                                            multiplier.animateTo(1f, growthSpring(currentStyle.animationDurationMs))
                                        }
                                    }
                                }
                                if (state.moving) {
                                    followFinger(position)
                                    change.consume()
                                    val openedAt = state.openedAt
                                    if (openedAt != null &&
                                        (position - openedAt).getDistance() > viewConfiguration.touchSlop
                                    ) {
                                        state.openedAt = null
                                    }
                                    val panel = state.panel
                                    if (state.openGroup >= 0 && panel != null) {
                                        // Out of the panel, once in it, is back to the top lens under the finger.
                                        if (panel.bounds.inflate(viewConfiguration.touchSlop).contains(position)) {
                                            state.enteredPanel = true
                                        } else if (state.enteredPanel) {
                                            closeGroup(resumeTop = true)
                                        }
                                    }
                                    // While the lens catches up with the finger, it's the lens's place that counts.
                                    val index = selectionAt(state.touch)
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
                            state.catchUp?.cancel()
                            state.finger = null
                            state.lensOffset = null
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
                            if (state.moving && !inGroup) {
                                state.hiding = true
                                scope.launch {
                                    multiplier.animateTo(0f, growthSpring(currentStyle.animationDurationMs))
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
            if (style.lensNames != LensNames.NONE) drawNames(items, drawEngine.rects, style, namePitch(), alpha = 1f)
            if (style.showTouchSelection && touch != null && m > 0f) drawTouchSelection(touch, m)
            if (style.showNameOnHover && state.moving && !inGroup && selected >= 0 && m > 0f && state.menuIndex < 0) {
                drawLabel(items[selected].label, drawEngine.rects, selected, labelStyle, m)
            }
            val panel = state.panel
            val shown = panelShown.value
            val group = panel?.let { items.getOrNull(it.group) }?.takeIf { it.isGroup }
            if (panel != null && group != null && shown > 0f) {
                drawRect(Color.Black.copy(alpha = PANEL_SCRIM_ALPHA * shown.coerceAtMost(1f)))
            }
        }

        // An open group is filled with the same color as its icon on the lens, and grows from that icon, as a Pixel
        // Launcher folder opens.
        val openPanel = state.panel
        val panelGroup = openPanel?.let { items.getOrNull(it.group) }?.takeIf { it.isGroup }
        if (openPanel != null && panelGroup != null && panelShown.value > 0f) {
            val panelContent = style.groupContentColor
            Box(
                Modifier
                    .offset { IntOffset(openPanel.bounds.left.roundToInt(), openPanel.bounds.top.roundToInt()) }
                    .size(
                        with(density) {
                            openPanel.bounds.width.toDp()
                        },
                        with(density) { openPanel.bounds.height.toDp() },
                    )
                    .graphicsLayer {
                        val shown = panelShown.value
                        val scale = PANEL_START_SCALE + (1f - PANEL_START_SCALE) * shown
                        scaleX = scale
                        scaleY = scale
                        alpha = shown.coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin(
                            (openPanel.anchor.center.x - openPanel.bounds.left) / openPanel.bounds.width,
                            (openPanel.anchor.center.y - openPanel.bounds.top) / openPanel.bounds.height,
                        )
                        shape = MenuShape
                        clip = true
                    }
                    .background(style.groupColor)
                    .drawBehind {
                        translate(-openPanel.bounds.left, -openPanel.bounds.top) {
                            drawPanelHeader(openPanel, panelGroup.label, backSymbol, panelContent)
                            drawGroupApps(panelGroup.children.orEmpty(), openPanel, style, panelContent)
                        }
                    },
            )
        }

        // In an open group, the touch indicator follows the finger over the panel, as it does over the lens.
        val groupTouch = state.touch.takeIf { style.showTouchSelection && state.openGroup >= 0 && state.moving }
        if (groupTouch != null) {
            Canvas(Modifier.fillMaxSize()) { drawTouchSelection(groupTouch, panelShown.value) }
        }

        if (rememberTouchExplorationEnabled()) {
            val panel = state.panel
            val group = items.getOrNull(state.openGroup)?.takeIf { it.isGroup }
            if (group != null && panel != null) {
                // An open group's apps, and its back target; the lens behind it isn't showing.
                AccessibleAppTargets(
                    group.children.orEmpty(),
                    style,
                    insets,
                    iconSizePx,
                    state.size,
                    rects = panel.cells,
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
    rects: List<Rect>? = null,
) {
    val engine = remember { LensEngine() }
    val scope = rememberCoroutineScope()
    // The app whose menu is open, by its key so it stays with the app if the list changes, and the menu's entries.
    var menu by remember { mutableStateOf<Pair<Any, List<LensMenuEntry>>?>(null) }
    if (size == IntSize.Zero) return
    engine.compute(items.size, size, insets, iconSizePx, null, 0f, style)
    val density = LocalDensity.current
    val menuLabel = stringResource(R.string.more_options)
    val openGroupLabel = stringResource(R.string.open_group)
    val resources = LocalResources.current
    val hasNotifications = stringResource(R.string.has_notifications)
    items.forEachIndexed { index, item ->
        val rect = rects?.getOrNull(index) ?: engine.rect(index)
        // Read out what the dot or count shows, after the name.
        val description = when {
            item.notifications <= 0 -> item.label

            style.notificationIndicator == NotificationIndicator.DOTS -> "${item.label}, $hasNotifications"

            style.notificationIndicator == NotificationIndicator.NUMBERS ->
                "${item.label}, " +
                    resources.getQuantityString(R.plurals.notification_count, item.notifications, item.notifications)

            else -> item.label
        }
        Box(
            Modifier
                .offset { IntOffset(rect.left.roundToInt(), rect.top.roundToInt()) }
                .size(with(density) { rect.width.toDp() }, with(density) { rect.height.toDp() })
                .semantics { contentDescription = description }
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
 * Where a group's panel opens: just big enough for its [count] apps in a grid, as a Pixel Launcher folder is, centered
 * on the group's icon ([anchor]) and kept within the lens's [insets] and a margin. A group too big for that fills the
 * lens, in as many columns as keep its icons largest.
 */
internal fun groupPanel(
    group: Int,
    count: Int,
    anchor: Rect,
    size: IntSize,
    insets: LensInsets,
    density: Density,
): GroupPanel = with(density) {
    val margin = PANEL_MARGIN.toPx()
    val padding = PANEL_PADDING.toPx()
    val header = PANEL_HEADER.toPx()
    val area = Rect(
        insets.left + margin,
        insets.top + margin,
        size.width - insets.right - margin,
        size.height - insets.bottom - margin,
    )
    val fullCellWidth = PANEL_CELL_WIDTH.toPx()
    val fullCellHeight = PANEL_CELL_HEIGHT.toPx()
    val gridWidth = area.width - 2 * padding
    val gridHeight = area.height - header - padding
    val apps = maxOf(1, count)

    /** How much a grid of [columns] has to shrink its cells to fit, if at all. */
    fun fitFor(columns: Int): Float = minOf(
        1f,
        gridWidth / (columns * fullCellWidth),
        gridHeight / (ceil(apps / columns.toDouble()).toFloat() * fullCellHeight),
    ).coerceAtLeast(0f)
    // As Pixel Launcher lays folders out: two columns up to four apps, three up to nine, then four.
    val pixelColumns = when {
        apps <= 1 -> 1
        apps <= 4 -> 2
        apps <= 9 -> 3
        else -> PANEL_COLUMNS
    }.coerceAtMost(apps)
    // A group too big for that fills the lens instead, in the columns that keep its icons largest.
    val big = fitFor(pixelColumns) < 1f
    val columns = if (big) (1..apps).maxBy { fitFor(it) } else pixelColumns
    val rows = ceil(apps / columns.toDouble()).toInt()
    val fit = fitFor(columns)
    val bounds = if (big) {
        area
    } else {
        // Wide enough for the title too.
        val width = maxOf(columns * fullCellWidth + 2 * padding, PANEL_MIN_WIDTH.toPx()).coerceAtMost(area.width)
        val height = header + rows * fullCellHeight + padding
        val left = (anchor.center.x - width / 2).coerceIn(area.left, maxOf(area.left, area.right - width))
        val top = (anchor.center.y - height / 2).coerceIn(area.top, maxOf(area.top, area.bottom - height))
        Rect(left, top, left + width, top + height)
    }
    // A big group's cells share out the whole lens; each app sits in the middle of its own.
    val cellWidth = if (big) gridWidth / columns else fullCellWidth
    val cellHeight = if (big) gridHeight / rows else fullCellHeight
    val gridLeft = bounds.left + (bounds.width - columns * cellWidth) / 2
    val cells = List(count) { i ->
        val x = gridLeft + i % columns * cellWidth
        val y = bounds.top + header + i / columns * cellHeight
        Rect(x, y, x + cellWidth, y + cellHeight)
    }
    val iconSize = PANEL_ICON.toPx() * fit
    val iconTop = PANEL_ICON_TOP.toPx() * fit + (cellHeight - fullCellHeight * fit) / 2
    val icons = cells.map { cell ->
        val x = cell.center.x - iconSize / 2
        Rect(x, cell.top + iconTop, x + iconSize, cell.top + iconTop + iconSize)
    }
    val target = PANEL_BACK_TARGET.toPx()
    val backInset = (header - target) / 2
    GroupPanel(
        group = group,
        bounds = bounds,
        back = Rect(
            bounds.left + backInset,
            bounds.top + backInset,
            bounds.left + backInset + target,
            bounds.top + backInset + target,
        ),
        anchor = anchor,
        cells = cells,
        icons = icons,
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

/** How much bigger the app under the finger grows in an open group. */
private const val PANEL_HOVER_GROWTH = 0.15f

/** Pixel Launcher's folders hold four apps across, more only when a big group needs them to fit. */
private const val PANEL_COLUMNS = 4
private val PANEL_CELL_WIDTH = 88.dp
private val PANEL_CELL_HEIGHT = 96.dp
private val PANEL_ICON = 52.dp
private val PANEL_ICON_TOP = 8.dp
private val PANEL_LABEL_GAP = 6.dp

/**
 * A name on the lens, drawn into [bitmap] at its largest size: the part of its line from [left] that its text (and
 * shadow) takes, [width] by [height] at its smallest size.
 */
internal class NameImage(val bitmap: Bitmap, val left: Float, val width: Float, val height: Float)

/** What the grid's column spacing at rest depends on. */
internal data class NamePitchKey(val count: Int, val size: IntSize, val insets: LensInsets, val iconSizePx: Float)

/** How much a name on the lens grows with its icon: from the size of an open group's names to the hover name's. */
private val NAME_MAX_GROWTH: Float get() = LENS_NAME_MAX_SIZE.value / PANEL_LABEL_SIZE.value

/** Room beside a name's text for its shadow, in its bitmap. */
private val NAME_SHADOW_ROOM = 2.dp

/** The new-app tag's radius: the smallest a notification dot is drawn. */
private val NEW_APP_TAG_RADIUS = 3.dp

/**
 * A notification dot's diameter, and a count's height, as fractions of the icon shape's size: Pixel Launcher's dot, and
 * about iOS's badge.
 */
private const val NOTIFICATION_DOT_SIZE = 0.228f
private const val NOTIFICATION_BADGE_SIZE = 0.4f

/** The smallest a count is drawn, so its number can still be read. */
private val MIN_COUNT_HEIGHT = 8.dp

/** How far a count's badge sits out past the outline, up and to the right, as a fraction of its height. */
private const val NOTIFICATION_BADGE_OUTSET = 0.2f

/** How much of a count's badge its number fills, and the room either side of it, as fractions of its height. */
private const val NOTIFICATION_TEXT_SHARE = 0.62f
private const val NOTIFICATION_TEXT_PADDING = 0.6f

/** The size a count's number is drawn at, before it's scaled to each badge: large, so it stays sharp. */
private val NOTIFICATION_TEXT_SIZE = 48.sp
private const val MAX_NOTIFICATION_COUNT = 99

/** The soft shadow under a dot or count, as the new-app tag has, and how far below it falls, of the shape's size. */
private const val NOTIFICATION_SHADOW = 0x40000000
private const val NOTIFICATION_SHADOW_OFFSET = 0.02f

/** Enough names on the lens for every app, at a couple of widths, before they're drawn afresh. */
private const val MAX_NAME_IMAGES = 600

/** How far a name on the lens sits beneath its icon, below the new-app tag, and the largest it grows to. */
private val LENS_NAME_GAP = 10.dp
private val LENS_NAME_MAX_SIZE = 18.sp

/** Keeps neighboring app names in an open group apart. */
private val PANEL_LABEL_INSET = 4.dp

/**
 * Whether [position] is on the held app ([anchor]) or its menu (its [items], within the menu's [edge] of padding), to
 * within [slop] as an open group's panel is, or in the gap straight between the two, which the finger crosses.
 */
internal fun withinMenu(position: Offset, anchor: Rect, items: List<Rect>, edge: Float, slop: Float): Boolean {
    val menu = Rect(
        items.minOf { it.left },
        items.minOf { it.top } - edge,
        items.maxOf { it.right },
        items.maxOf { it.bottom } + edge,
    )
    val above = if (menu.bottom <= anchor.top) menu else anchor
    val below = if (above === menu) anchor else menu
    val gap = Rect(
        maxOf(menu.left, anchor.left),
        above.bottom,
        minOf(menu.right, anchor.right),
        below.top,
    )
    return menu.inflate(slop).contains(position) || anchor.inflate(slop).contains(position) ||
        (gap.width > 0f && gap.height > 0f && gap.inflate(slop).contains(position))
}

/**
 * After the app menu closes, how long the lens takes to close about two thirds of the distance left to the finger:
 * it's there in about three times this, as the menu fades.
 */
private const val CATCH_UP_TIME_MS = 35f
private const val NANOS_PER_MS = 1_000_000f

/** The app menu's own padding beyond its items, which counts as the menu when the finger moves away from it. */
private val MENU_EDGE = 8.dp
private val PANEL_LABEL_SIZE = 14.sp
private val PANEL_LABEL_LINE_HEIGHT = 20.sp
private val PANEL_MIN_WIDTH = 216.dp
private val PANEL_MARGIN = 16.dp
private val PANEL_PADDING = 12.dp
private val PANEL_HEADER = 64.dp
private val PANEL_BACK_TARGET = 48.dp

/** How often a resting finger's hold is checked, as the lens grows beneath it. */
private const val HOLD_CHECK_MS = 50L

/** Size of the outline drawn around the finger when touch selection is shown. */
private val TOUCH_SELECTION_SIZE = 100.dp

/** The lens's growth spring; see [LENS_GROWTH_DAMPING_RATIO] for why it's bouncier than the preview's. */
private fun growthSpring(durationMs: Int) = lensSpring<Float>(durationMs, dampingRatio = LENS_GROWTH_DAMPING_RATIO)

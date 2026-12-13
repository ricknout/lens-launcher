package nickrout.lenslauncher.widgets

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.flow.collectLatest
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.widgets.HomeWidget
import nickrout.lenslauncher.data.widgets.WidgetCell
import nickrout.lenslauncher.data.widgets.WidgetLayout
import nickrout.lenslauncher.settings.components.GridUnit
import nickrout.lenslauncher.settings.components.PageMargin
import nickrout.lenslauncher.settings.components.StretchWhenContentFits
import nickrout.lenslauncher.settings.components.StrokeWidth
import nickrout.lenslauncher.settings.components.Symbol
import nickrout.lenslauncher.theme.BodyStyle
import nickrout.lenslauncher.theme.LensPalette

/**
 * Colors for content drawn straight on home's background, the wallpaper or a solid color: [content] on it, [fill]
 * on a [content] fill, and a [shadow] for text. Light content suits most wallpapers; [darkContent] is for light ones.
 * Home takes them from Lens Launcher's palette ([light], [dark]), so they're tinted like the rest of the app.
 */
@Immutable
data class WallpaperContent(val content: Color, val fill: Color, val shadow: Shadow?, val darkContent: Boolean) {
    companion object {
        /** The lens labels' soft shadow, so light text still reads where the wallpaper is pale. */
        private val TextShadow = Shadow(color = Color(0x80000000), offset = Offset(1f, 1f), blurRadius = 2f)

        /** Light content: the dark theme's [palette], its near-white primary on its near-black background. */
        fun light(palette: LensPalette) = WallpaperContent(palette.primary, palette.background, TextShadow, false)

        /** Dark content, for a light wallpaper or color: the light theme's [palette]. */
        fun dark(palette: LensPalette) = WallpaperContent(palette.primary, palette.background, null, true)

        /** Plain white content, as home has by default. */
        val Light = WallpaperContent(Color.White, Color(0xFF1F1F1F), TextShadow, darkContent = false)

        /** Plain near-black content. */
        val Dark = WallpaperContent(Color(0xFF1F1F1F), Color.White, null, darkContent = true)
    }
}

/** The [WallpaperContent] for home's background, which home provides. */
val LocalWallpaperContent = staticCompositionLocalOf { WallpaperContent.Light }

/** Content drawn straight on home's background. */
val OnWallpaper: Color
    @Composable @ReadOnlyComposable
    get() = LocalWallpaperContent.current.content

/** Content on an [OnWallpaper] fill. */
val OnWallpaperFill: Color
    @Composable @ReadOnlyComposable
    get() = LocalWallpaperContent.current.fill

/** Text on home's background. */
private val WallpaperText: TextStyle
    @Composable @ReadOnlyComposable
    get() = BodyStyle.copy(color = OnWallpaper, shadow = LocalWallpaperContent.current.shadow)

/**
 * The widgets page: [widgets] on a grid of [WidgetLayout.columnsFor] columns and rows [WidgetLayout.ROW_HEIGHT_DP]
 * high, packed by [WidgetLayout]. With none, it offers to add one.
 *
 * Long-pressing a widget edits it ([editing]): it's outlined, with a remove button at its top corner and a resize
 * handle on each edge, and dragging it moves it through the order. Long-pressing empty space adds a widget. Tapping
 * anywhere else, or back, finishes. [content] draws each widget at the size given.
 *
 * Widgets fade in and out as they're added and removed, and move and resize smoothly.
 */
@Composable
fun WidgetsPage(
    widgets: List<HomeWidget>,
    editing: Int?,
    onEditingChange: (Int?) -> Unit,
    limits: (HomeWidget, WidgetGridSize) -> SpanLimits,
    onResize: (id: Int, colSpan: Int, rowSpan: Int) -> Unit,
    onReorder: (List<Int>) -> Unit,
    onRemove: (Int) -> Unit,
    onAdd: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    /** What a screen reader calls each widget, such as its name. */
    label: (HomeWidget) -> String = { "" },
    content: @Composable (HomeWidget, DpSize) -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val direction = LocalLayoutDirection.current
        // The page's height inside its padding: the grid fills at least this, so empty space is part of it.
        val available = (
            maxHeight - contentPadding.calculateTopPadding() - contentPadding.calculateBottomPadding() - GridUnit * 2
            ).coerceAtLeast(0.dp)
        val side = PageMargin - GridUnit
        // In landscape the padding includes the side insets, as for a camera cutout.
        val width = maxWidth - contentPadding.calculateStartPadding(direction) -
            contentPadding.calculateEndPadding(direction) - side * 2
        val columns = WidgetLayout.columnsFor(LocalConfiguration.current.smallestScreenWidthDp)
        val grid = with(density) {
            WidgetGridSize(
                columns = columns,
                columnPx = (width / columns).roundToPx(),
                rowPx = WidgetLayout.ROW_HEIGHT_DP.dp.roundToPx(),
            )
        }
        // The page stretches at its ends like Settings, even when its widgets fit without scrolling.
        val scroll = rememberScrollState()
        val overscroll = rememberOverscrollEffect()
        val stretch = remember(scroll, overscroll) { StretchWhenContentFits(scroll, overscroll) }
        Column(
            Modifier
                .fillMaxSize()
                .nestedScroll(stretch)
                .verticalScroll(scroll, overscroll, enabled = editing == null)
                // A tap on the page around the widgets finishes editing too; the grid handles its own touches.
                .pointerInput(editing != null) {
                    if (editing != null) {
                        detectTapGestures(
                            onLongPress = {
                                onEditingChange(null)
                                onAdd()
                            },
                            onTap = { onEditingChange(null) },
                        )
                    }
                }
                .padding(contentPadding)
                .padding(horizontal = side, vertical = GridUnit),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
            AnimatedContent(
                targetState = widgets.isEmpty(),
                transitionSpec = { fadeIn(effects) togetherWith fadeOut(effects) },
                label = "widgets",
            ) { empty ->
                if (empty) {
                    Column(
                        Modifier.fillMaxWidth().height(available),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            stringResource(R.string.widgets_empty),
                            style = WallpaperText,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = GridUnit * 2, vertical = GridUnit * 3),
                        )
                        AddWidgetButton(onAdd)
                    }
                } else {
                    WidgetGrid(
                        widgets = widgets,
                        editing = editing,
                        onEditingChange = onEditingChange,
                        grid = grid,
                        limits = limits,
                        label = label,
                        onResize = onResize,
                        onReorder = onReorder,
                        onRemove = onRemove,
                        onAdd = onAdd,
                        minHeightPx = with(density) { available.roundToPx() },
                        content = content,
                    )
                }
            }
        }
    }
}

/**
 * What the grid shows while a widget is being moved or resized, and until the stored widgets catch up: [order] and
 * [spans] stay until then, so a widget doesn't spring back to where it was before settling where it's put.
 */
private class EditPreview {
    var order: List<Int>? by mutableStateOf(null)
    var spans: Pair<Int, Int>? by mutableStateOf(null)

    /** Where the widget being moved is, under the finger. */
    var dragTopLeft: Offset? by mutableStateOf(null)

    /** Where the outline is while a handle is dragged: it follows the finger, and the widget snaps to cells. */
    var frame: Rect? by mutableStateOf(null)

    /** Whether a move or resize is under way. */
    var active by mutableStateOf(false)
}

/** A widget's place on the grid as it animates there, and how visible it is as it fades in or out. */
private class WidgetMotion(rect: Rect, visible: Boolean) {
    val rect = Animatable(rect, Rect.VectorConverter)
    val alpha = Animatable(if (visible) 1f else 0f)
}

@Composable
private fun WidgetGrid(
    widgets: List<HomeWidget>,
    editing: Int?,
    onEditingChange: (Int?) -> Unit,
    grid: WidgetGridSize,
    limits: (HomeWidget, WidgetGridSize) -> SpanLimits,
    label: (HomeWidget) -> String,
    onResize: (Int, Int, Int) -> Unit,
    onReorder: (List<Int>) -> Unit,
    onRemove: (Int) -> Unit,
    onAdd: () -> Unit,
    minHeightPx: Int,
    content: @Composable (HomeWidget, DpSize) -> Unit,
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Rect>()
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val (columns, columnPx, rowPx) = grid
    val preview = remember { EditPreview() }
    val byId = widgets.associateBy { it.id }
    // Once the stored widgets change, they show what was previewed.
    LaunchedEffect(widgets) {
        if (!preview.active) {
            preview.order = null
            preview.spans = null
        }
    }
    val order = preview.order?.filter { it in byId }?.let { kept -> kept + (byId.keys - kept.toSet()) }
        ?: widgets.map { it.id }
    val state = GridState(order, editing, preview.spans, byId, grid)
    // Where each widget is headed: its cell, or under the finger while it's moved.
    val targets = order.associateWith { id ->
        val rect = state.rect(id)
        preview.dragTopLeft.takeIf { id == editing }?.let { Rect(it, rect.size) } ?: rect
    }
    val currentTargets by rememberUpdatedState(targets)

    // Widgets shown last time, so one that's removed can fade out where it was.
    val shown = remember { mutableMapOf<Int, HomeWidget>() }
    val motions = remember { mutableMapOf<Int, WidgetMotion>() }
    // Bumped as a removed widget finishes fading, to recompose without it.
    var settled by remember { mutableIntStateOf(0) }
    val leaving = settled.let { shown.filterKeys { id -> id !in byId } }
    // The first widgets shown are simply there; later ones fade in.
    val first = motions.isEmpty() && shown.isEmpty()
    order.forEach { id -> motions.getOrPut(id) { WidgetMotion(targets.getValue(id), visible = first) } }
    SideEffect { shown.putAll(byId) }

    // The outline, as it fades in and out and follows the widget being edited.
    val frame = remember { Animatable(Rect.Zero, Rect.VectorConverter) }
    val frameAlpha = remember { Animatable(0f) }
    val currentEditing by rememberUpdatedState(editing)
    LaunchedEffect(editing != null) { frameAlpha.animateTo(if (editing != null) 1f else 0f, effects) }
    LaunchedEffect(Unit) {
        snapshotFlow {
            val id = currentEditing
            val target = preview.frame ?: id?.let { currentTargets[it] }
            Triple(target, preview.frame != null || (id != null && preview.dragTopLeft != null), frameAlpha.value == 0f)
        }.collectLatest { (target, following, hidden) ->
            when {
                target == null -> Unit
                following || hidden -> frame.snapTo(target)
                else -> frame.animateTo(target, spatial)
            }
        }
    }

    val current by rememberUpdatedState(state)
    val currentLimits by rememberUpdatedState(limits)
    val currentOnEditing by rememberUpdatedState(onEditingChange)
    val currentOnResize by rememberUpdatedState(onResize)
    val currentOnReorder by rememberUpdatedState(onReorder)
    val currentOnAdd by rememberUpdatedState(onAdd)
    // From a widget's cell to the centerline of its outline's stroke, where the handles and remove button center.
    val inset = with(density) { (GridUnit + StrokeWidth / 2).toPx() }
    val handleRadius = with(density) { HandleTouch.toPx() / 2 }

    // A screen reader's way to do what a long press and drags do: actions on each widget, and adding one.
    val earlier = stringResource(R.string.widget_move_earlier)
    val later = stringResource(R.string.widget_move_later)
    val wider = stringResource(R.string.widget_wider)
    val narrower = stringResource(R.string.widget_narrower)
    val taller = stringResource(R.string.widget_taller)
    val shorter = stringResource(R.string.widget_shorter)
    val remove = stringResource(R.string.widget_remove)
    val add = stringResource(R.string.add_widget)
    fun accessibleActions(id: Int, state: GridState, widget: HomeWidget): List<CustomAccessibilityAction> {
        fun action(label: String, run: () -> Unit) = CustomAccessibilityAction(label) { run().let { true } }
        val index = state.order.indexOf(id)
        val (cols, rows) = state.spansOf(id)
        val limit = currentLimits(widget, grid)
        val maxCols = minOf(limit.maxCols, columns)
        fun moved(by: Int) = state.order.toMutableList().apply { add(index + by, removeAt(index)) }
        return listOfNotNull(
            if (index > 0) action(earlier) { currentOnReorder(moved(-1)) } else null,
            if (index < state.order.lastIndex) action(later) { currentOnReorder(moved(1)) } else null,
            if (cols < maxCols) action(wider) { currentOnResize(id, cols + 1, rows) } else null,
            if (cols > limit.minCols) action(narrower) { currentOnResize(id, cols - 1, rows) } else null,
            if (rows < limit.maxRows) action(taller) { currentOnResize(id, cols, rows + 1) } else null,
            if (rows > limit.minRows) action(shorter) { currentOnResize(id, cols, rows - 1) } else null,
            action(remove) { onRemove(id) },
            action(add) { currentOnAdd() },
        )
    }

    Layout(
        content = {
            (order + leaving.keys).forEach { id ->
                key(id) {
                    val widget = byId[id] ?: leaving.getValue(id)
                    val motion = motions.getValue(id)
                    val isLeaving = id !in byId
                    LaunchedEffect(isLeaving) {
                        if (isLeaving) {
                            motion.alpha.animateTo(0f, effects)
                            motions.remove(id)
                            shown.remove(id)
                            settled++
                        } else {
                            motion.alpha.animateTo(1f, effects)
                        }
                    }
                    if (!isLeaving) {
                        LaunchedEffect(motion) {
                            snapshotFlow {
                                currentTargets[id] to (id == currentEditing && preview.dragTopLeft != null)
                            }.collectLatest { (target, dragged) ->
                                when {
                                    target == null -> Unit
                                    dragged -> motion.rect.snapTo(target)
                                    else -> motion.rect.animateTo(target, spatial)
                                }
                            }
                        }
                    }
                    val (cols, rowSpan) = if (isLeaving) {
                        widget.colSpan.coerceIn(
                            1,
                            columns,
                        ) to widget.rowSpan
                    } else {
                        state.spansOf(id)
                    }
                    val size = with(density) {
                        DpSize((cols * columnPx).toDp() - WidgetMargin * 2, (rowSpan * rowPx).toDp() - WidgetMargin * 2)
                    }
                    val actions = if (isLeaving) emptyList() else accessibleActions(id, state, widget)
                    Box(
                        Modifier
                            .layoutId(id)
                            // Moving, resizing and removing take a long press and drags, so a screen reader finds
                            // them as actions on the widget, named before its own content.
                            .semantics {
                                if (!isLeaving) contentDescription = label(widget)
                                customActions = actions
                            }
                            .graphicsLayer { alpha = motion.alpha.value }
                            .padding(WidgetMargin),
                    ) { content(widget, size) }
                }
            }
            if (editing != null || frameAlpha.value > 0f) {
                Box(
                    Modifier
                        .layoutId(FRAME_ID)
                        .graphicsLayer {
                            alpha = frameAlpha.value
                            // Fading through an offscreen buffer would clip the handles and remove button, which
                            // reach past the frame's bounds, until the fade ends.
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        }
                        .padding(GridUnit),
                ) {
                    EditFrame(onRemove = { currentEditing?.let(onRemove) })
                }
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(grid) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val state = current
                    val editingId = state.editing
                    if (editingId == null) {
                        // Watches for a long press without taking the touch, so widgets work as usual until then.
                        // On a widget it edits that widget; on empty space it adds one.
                        val id = state.order.firstOrNull { state.rect(it).contains(down.position) }
                        // Null when the wait times out with the finger still resting: a long press.
                        val lifted = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                            var moved = false
                            while (!moved) {
                                val change = awaitPointerEvent(PointerEventPass.Initial).changes
                                    .firstOrNull { it.id == down.id }
                                moved = change == null || !change.pressed ||
                                    (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                            }
                            true
                        }
                        val held = lifted == null
                        if (!held) return@awaitEachGesture
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (id == null) {
                            currentOnAdd()
                            return@awaitEachGesture
                        }
                        currentOnEditing(id)
                        moveDrag(down.id, id, state, preview, onTick = {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                        }) { currentOnReorder(it) }
                        return@awaitEachGesture
                    }
                    val rect = state.rect(editingId)
                    val remove = Offset(rect.right - inset, rect.top + inset)
                    val edge = listOf(
                        Offset(rect.left + inset, rect.center.y) to Edge.LEFT,
                        Offset(rect.right - inset, rect.center.y) to Edge.RIGHT,
                        Offset(rect.center.x, rect.top + inset) to Edge.TOP,
                        Offset(rect.center.x, rect.bottom - inset) to Edge.BOTTOM,
                    ).firstOrNull { (handle, _) -> (down.position - handle).getDistance() <= handleRadius }?.second
                    when {
                        // The remove button takes its own taps.
                        (down.position - remove).getDistance() <= handleRadius -> Unit

                        edge != null -> {
                            down.consume()
                            val widget = state.widgets.getValue(editingId)
                            val bounds = currentLimits(widget, state.grid)
                            val start = state.spansOf(editingId)
                            preview.active = true
                            var drag = Offset.Zero
                            while (true) {
                                val change = awaitPointerEvent(PointerEventPass.Initial).changes
                                    .firstOrNull { it.id == down.id } ?: break
                                // Read before consuming: a consumed change reports no movement.
                                drag += change.positionChange()
                                change.consume()
                                if (!change.pressed) break
                                // The outline's edge follows the finger, as far as the widget can grow or shrink.
                                val outline = resizedFrame(rect, edge, drag, bounds, state.grid)
                                preview.frame = outline
                                val spans = bounds.clamp(
                                    (outline.width / columnPx).roundToInt(),
                                    (outline.height / rowPx).roundToInt(),
                                )
                                if (spans != (preview.spans ?: start)) {
                                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                }
                                preview.spans = spans
                            }
                            preview.frame = null
                            preview.active = false
                            val spans = preview.spans
                            if (spans != null && spans != start) {
                                currentOnResize(editingId, spans.first, spans.second)
                            } else {
                                preview.spans = null
                            }
                        }

                        rect.contains(down.position) -> {
                            down.consume()
                            moveDrag(down.id, editingId, state, preview, onTick = {
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                            }) { currentOnReorder(it) }
                        }

                        else -> {
                            // A touch anywhere else finishes editing. Held, it does what it would have done if
                            // nothing were being edited: on another widget it edits that one, and on empty space
                            // it adds one.
                            down.consume()
                            val other = state.order.firstOrNull {
                                it != editingId &&
                                    state.rect(it).contains(down.position)
                            }
                            var lifted = false
                            val released = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                var moved = false
                                while (!moved && !lifted) {
                                    val change = awaitPointerEvent(PointerEventPass.Initial).changes
                                        .firstOrNull { it.id == down.id }
                                    change?.consume()
                                    lifted = change == null || !change.pressed
                                    moved = change != null && change.pressed &&
                                        (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                                }
                                true
                            }
                            if (released == null) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (other == null) {
                                    currentOnEditing(null)
                                    currentOnAdd()
                                } else {
                                    currentOnEditing(other)
                                    moveDrag(down.id, other, state, preview, onTick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                                    }) { currentOnReorder(it) }
                                }
                                return@awaitEachGesture
                            }
                            while (!lifted) {
                                val change = awaitPointerEvent(PointerEventPass.Initial).changes
                                    .firstOrNull { it.id == down.id }
                                change?.consume()
                                lifted = change == null || !change.pressed
                            }
                            currentOnEditing(null)
                        }
                    }
                }
            },
    ) { measurables, constraints ->
        val placed = measurables.map { measurable ->
            val id = measurable.layoutId
            val rect = if (id == FRAME_ID) frame.value else motions[id]?.rect?.value ?: Rect.Zero
            val placeable = measurable.measure(
                Constraints.fixed(
                    rect.width.roundToInt().coerceAtLeast(0),
                    rect.height.roundToInt().coerceAtLeast(0),
                ),
            )
            Triple(
                placeable,
                rect,
                if (id == FRAME_ID) {
                    2f
                } else if (id == editing) {
                    1f
                } else {
                    0f
                },
            )
        }
        layout(constraints.maxWidth, maxOf(state.rows * rowPx, minHeightPx)) {
            placed.forEach { (placeable, rect, z) ->
                placeable.place(rect.left.roundToInt(), rect.top.roundToInt(), zIndex = z)
            }
        }
    }
}

/** The layout ID of the outline drawn over the widget being edited. */
private const val FRAME_ID = "frame"

/**
 * The outline of a widget whose [edge] has been dragged by [drag] from [start]: that edge follows the finger, kept
 * to the sizes [bounds] allow and within the grid.
 */
private fun resizedFrame(start: Rect, edge: Edge, drag: Offset, bounds: SpanLimits, grid: WidgetGridSize): Rect {
    val minWidth = (bounds.minCols * grid.columnPx).toFloat()
    val maxWidth = (bounds.maxCols * grid.columnPx).toFloat()
    val minHeight = (bounds.minRows * grid.rowPx).toFloat()
    val maxHeight = (bounds.maxRows * grid.rowPx).toFloat()
    val gridWidth = (grid.columns * grid.columnPx).toFloat()
    fun Float.within(low: Float, high: Float) = coerceIn(low, maxOf(low, high))
    return when (edge) {
        Edge.LEFT -> start.copy(
            left = (start.left + drag.x).within(maxOf(0f, start.right - maxWidth), start.right - minWidth),
        )

        Edge.RIGHT -> start.copy(
            right = (start.right + drag.x).within(start.left + minWidth, minOf(gridWidth, start.left + maxWidth)),
        )

        Edge.TOP -> start.copy(
            top = (start.top + drag.y).within(maxOf(0f, start.bottom - maxHeight), start.bottom - minHeight),
        )

        Edge.BOTTOM -> start.copy(
            bottom = (start.bottom + drag.y).within(start.top + minHeight, start.top + maxHeight),
        )
    }
}

/**
 * The grid's widgets in [order], packed into [grid], with the one being [editing] at its [previewSpans] if it's
 * being resized. The gesture handler reads the latest one as it recomposes.
 */
private class GridState(
    val order: List<Int>,
    val editing: Int?,
    private val previewSpans: Pair<Int, Int>?,
    val widgets: Map<Int, HomeWidget>,
    val grid: WidgetGridSize,
) {
    fun spansOf(id: Int): Pair<Int, Int> = previewSpans.takeIf { id == editing }
        ?: widgets.getValue(id).let { it.colSpan.coerceIn(1, grid.columns) to it.rowSpan }

    fun pack(ids: List<Int>): List<WidgetCell> = WidgetLayout.pack(ids.map(::spansOf), grid.columns)

    private val cells = pack(order)

    val rows = WidgetLayout.rowCount(order.map(::spansOf), cells)

    /** Where widget [id] sits, in px. */
    fun rect(id: Int): Rect {
        val cell = cells[order.indexOf(id)]
        val (cols, rowSpan) = spansOf(id)
        return Rect(
            Offset((cell.column * grid.columnPx).toFloat(), (cell.row * grid.rowPx).toFloat()),
            Size((cols * grid.columnPx).toFloat(), (rowSpan * grid.rowPx).toFloat()),
        )
    }
}

/**
 * Moves widget [id] with the finger [pointer], reordering live: the widget takes whichever place in the order puts
 * it nearest where it's been dragged, with an [onTick] each time. Stores the new order on release, and the widget settles into its place.
 */
private suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.moveDrag(
    pointer: androidx.compose.ui.input.pointer.PointerId,
    id: Int,
    state: GridState,
    preview: EditPreview,
    onTick: () -> Unit,
    onReorder: (List<Int>) -> Unit,
) {
    val start = state.order
    var topLeft = state.rect(id).topLeft
    var order = start
    preview.active = true
    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == pointer } ?: break
        val delta = change.positionChange()
        change.consume()
        if (!change.pressed) break
        if (delta == Offset.Zero) continue
        topLeft += delta
        preview.dragTopLeft = topLeft
        val others = order - id
        val best = (0..others.size).minBy { index ->
            val candidate = others.toMutableList().apply { add(index, id) }
            val cell = state.pack(candidate)[index]
            (Offset((cell.column * state.grid.columnPx).toFloat(), (cell.row * state.grid.rowPx).toFloat()) - topLeft)
                .getDistanceSquared()
        }
        val next = others.toMutableList().apply { add(best, id) }
        if (next != order) {
            order = next
            preview.order = next
            // A tick as widgets trade places, as when dragging apps into order.
            onTick()
        }
    }
    preview.dragTopLeft = null
    preview.active = false
    if (order != start) onReorder(order) else preview.order = null
}

/** The outline, remove button and four resize handles on the widget being edited. */
@Composable
private fun EditFrame(onRemove: () -> Unit) {
    val radius = widgetCornerRadius() + WidgetInset
    // The remove button centers on the middle of the outline's top end corner: halfway round the stroke's curve,
    // which runs that far in from the corner of the outline's bounds on each side.
    val cornerInset = radius - (radius - StrokeWidth / 2) / sqrt(2f)
    Box(Modifier.fillMaxSize()) {
        // Drawn first, beneath the remove button: a border modifier on this box would draw over its children, and
        // the outline's corner runs right through the button.
        Box(Modifier.matchParentSize().border(StrokeWidth, OnWallpaper, RoundedCornerShape(radius)))
        val remove = stringResource(R.string.widget_remove)
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = HandleSize / 2 - cornerInset, y = cornerInset - HandleSize / 2)
                .size(HandleSize)
                .background(OnWallpaper, CircleShape)
                .clickable(onClickLabel = remove, role = Role.Button, onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Symbol(
                R.drawable.ic_close,
                contentDescription = remove,
                tint = OnWallpaperFill,
            )
        }
        ResizeHandle(Modifier.align(Alignment.CenterStart).offset(x = -HandleTouch / 2 + StrokeWidth / 2))
        ResizeHandle(Modifier.align(Alignment.CenterEnd).offset(x = HandleTouch / 2 - StrokeWidth / 2))
        ResizeHandle(Modifier.align(Alignment.TopCenter).offset(y = -HandleTouch / 2 + StrokeWidth / 2))
        ResizeHandle(Modifier.align(Alignment.BottomCenter).offset(y = HandleTouch / 2 - StrokeWidth / 2))
    }
}

/** The four handles that resize the widget being edited, one on each edge. */
private enum class Edge { LEFT, RIGHT, TOP, BOTTOM }

/**
 * A dot centered on one edge of the outline. The grid handles its drags; the dot only marks it, over a touch area
 * that's kept from the system's back gesture, since side handles can sit at the screen's edge.
 */
@Composable
private fun ResizeHandle(modifier: Modifier) {
    Box(modifier.size(HandleTouch).systemGestureExclusion(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(ResizeDotSize).background(OnWallpaper, CircleShape))
    }
}

/** A stroked pill on the wallpaper. */
@Composable
private fun AddWidgetButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .heightIn(min = GridUnit * 6)
            .border(StrokeWidth, OnWallpaper, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = GridUnit * 2, end = GridUnit * 3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GridUnit),
    ) {
        Symbol(R.drawable.ic_add, contentDescription = null, tint = OnWallpaper)
        Text(stringResource(R.string.add_widget), style = WallpaperText, color = OnWallpaper)
    }
}

/**
 * Stands in for a widget Android no longer has, as after a restore before it's mapped, or when its app is gone:
 * the app's [label], and a tap adds it again.
 */
@Composable
fun WidgetPlaceholder(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    // One line each, so both fit in a single row.
    Column(
        modifier
            .fillMaxSize()
            .border(StrokeWidth, OnWallpaper, RoundedCornerShape(widgetCornerRadius()))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = GridUnit),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, style = WallpaperText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            stringResource(R.string.widget_add_again),
            style = WallpaperText,
            color = OnWallpaper.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The remove button: a 24dp symbol, as every close symbol in the app is, on a circle as tall as the home
 * indicator's pill.
 */
private val HandleSize = GridUnit * 4
private val ResizeDotSize = GridUnit * 1.5f

/** Where a touch lands on a handle: 48dp across, around its center. */
private val HandleTouch = GridUnit * 6

/**
 * The corners widgets have: on Android 12+ they round to the system's widget radius; before that, the menus'
 * corners. The placeholder takes it, and the outline, [WidgetInset] further out, adds that to it so it runs evenly
 * around the widget.
 */
@Composable
internal fun widgetCornerRadius(): Dp {
    val resources = LocalResources.current
    val density = LocalDensity.current
    return remember(resources, density) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            with(density) { resources.getDimension(android.R.dimen.system_app_widget_background_radius).toDp() }
        } else {
            MenuCornerRadius
        }
    }
}

/**
 * The space between a widget and its outline when it's edited. Lens Launcher adds it rather than the widget view's own
 * padding, which varies, so the outline's corners can follow the widget's.
 */
val WidgetInset = GridUnit

/** The space around a widget in its cell: the outline sits [GridUnit] in, and the widget [WidgetInset] further. */
internal val WidgetMargin = GridUnit + WidgetInset

private val MenuCornerRadius = GridUnit * 3

package nickrout.lenslauncher.widgets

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.math.sqrt
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.widgets.HomeWidget
import nickrout.lenslauncher.data.widgets.WidgetCell
import nickrout.lenslauncher.data.widgets.WidgetLayout
import nickrout.lenslauncher.settings.components.GridUnit
import nickrout.lenslauncher.settings.components.MenuCornerRadius
import nickrout.lenslauncher.settings.components.MenuShape
import nickrout.lenslauncher.settings.components.PageMargin
import nickrout.lenslauncher.settings.components.StrokeWidth
import nickrout.lenslauncher.settings.components.Symbol
import nickrout.lenslauncher.theme.BodyStyle

/** Content drawn straight on the wallpaper, as the lens's labels are. */
val OnWallpaper = Color.White

/** Content on an [OnWallpaper] fill. */
val OnWallpaperFill = Color(0xFF1F1F1F)

/** Text on the wallpaper, with the lens labels' soft shadow so it reads over light wallpapers too. */
private val WallpaperText = BodyStyle.copy(
    color = OnWallpaper,
    shadow = Shadow(color = Color(0x80000000), offset = Offset(1f, 1f), blurRadius = 2f),
)

/**
 * The widgets page: [widgets] in two columns of rows [WidgetLayout.ROW_HEIGHT_DP] high, packed by [WidgetLayout],
 * then an "Add widget" button.
 *
 * Long-pressing a widget edits it ([editing]): it's outlined, with a remove button at its top corner and a resize
 * handle at its bottom one, and dragging it moves it through the order. Tapping anywhere else, or back, finishes.
 * [content] draws each widget at the size given.
 */
@Composable
fun WidgetsPage(
    widgets: List<HomeWidget>,
    editing: Int?,
    onEditingChange: (Int?) -> Unit,
    limits: (HomeWidget, columnPx: Int, rowPx: Int) -> SpanLimits,
    onResize: (id: Int, colSpan: Int, rowSpan: Int) -> Unit,
    onReorder: (List<Int>) -> Unit,
    onRemove: (Int) -> Unit,
    onAdd: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    content: @Composable (HomeWidget, DpSize) -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current
        // The page's height inside its padding: the grid fills at least this, so empty space is part of it.
        val available = (
            maxHeight - contentPadding.calculateTopPadding() - contentPadding.calculateBottomPadding() - GridUnit * 2
            ).coerceAtLeast(0.dp)
        val side = PageMargin - GridUnit
        val columnPx = with(density) { ((maxWidth - side * 2) / WidgetLayout.COLUMNS).roundToPx() }
        val rowPx = with(density) { WidgetLayout.ROW_HEIGHT_DP.dp.roundToPx() }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState(), enabled = editing == null)
                // A tap on the page around the widgets finishes editing too; the grid handles its own touches.
                .pointerInput(editing != null) {
                    if (editing != null) detectTapGestures { onEditingChange(null) }
                }
                .padding(contentPadding)
                .padding(horizontal = side, vertical = GridUnit),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (widgets.isEmpty()) {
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
                    columnPx = columnPx,
                    rowPx = rowPx,
                    limits = limits,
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

/** What the grid shows while a widget is being moved or resized, before it's stored. */
private class EditPreview {
    var order: List<Int>? by mutableStateOf(null)
    var spans: Pair<Int, Int>? by mutableStateOf(null)
    var dragTopLeft: Offset? by mutableStateOf(null)
}

@Composable
private fun WidgetGrid(
    widgets: List<HomeWidget>,
    editing: Int?,
    onEditingChange: (Int?) -> Unit,
    columnPx: Int,
    rowPx: Int,
    limits: (HomeWidget, Int, Int) -> SpanLimits,
    onResize: (Int, Int, Int) -> Unit,
    onReorder: (List<Int>) -> Unit,
    onRemove: (Int) -> Unit,
    onAdd: () -> Unit,
    minHeightPx: Int,
    content: @Composable (HomeWidget, DpSize) -> Unit,
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val preview = remember { EditPreview() }
    val byId = widgets.associateBy { it.id }
    val order = preview.order?.filter { it in byId } ?: widgets.map { it.id }
    fun spansOf(id: Int): Pair<Int, Int> = if (id == editing &&
        preview.spans != null
    ) {
        preview.spans!!
    } else {
        byId.getValue(id).let { it.colSpan to it.rowSpan }
    }
    fun pack(ids: List<Int>): List<WidgetCell> = WidgetLayout.pack(ids.map(::spansOf))
    val cells = pack(order)
    val rows = WidgetLayout.rowCount(order.map(::spansOf), cells)
    fun rectOf(ids: List<Int>, packed: List<WidgetCell>, id: Int): Rect {
        val cell = packed[ids.indexOf(id)]
        val (cols, rowSpan) = spansOf(id)
        return Rect(
            Offset((cell.column * columnPx).toFloat(), (cell.row * rowPx).toFloat()),
            androidx.compose.ui.geometry.Size((cols * columnPx).toFloat(), (rowSpan * rowPx).toFloat()),
        )
    }

    val current by rememberUpdatedState(
        GridState(order, editing, { id -> rectOf(order, cells, id) }, ::pack, byId, columnPx, rowPx),
    )
    val currentLimits by rememberUpdatedState(limits)
    val currentOnEditing by rememberUpdatedState(onEditingChange)
    val currentOnResize by rememberUpdatedState(onResize)
    val currentOnReorder by rememberUpdatedState(onReorder)
    val currentOnAdd by rememberUpdatedState(onAdd)
    val inset = with(density) { GridUnit.toPx() }
    val handleRadius = with(density) { HandleTouch.toPx() / 2 }
    val cornerInset = with(density) { CornerInset.toPx() }

    Layout(
        content = {
            order.forEach { id ->
                key(id) {
                    val widget = byId.getValue(id)
                    val (cols, rowSpan) = spansOf(id)
                    val size = with(density) {
                        DpSize((cols * columnPx).toDp() - GridUnit * 2, (rowSpan * rowPx).toDp() - GridUnit * 2)
                    }
                    Box(Modifier.padding(GridUnit)) {
                        content(widget, size)
                        if (id == editing) EditFrame(onRemove = { onRemove(id) })
                    }
                }
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(columnPx, rowPx) {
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
                        moveDrag(down.id, id, state, preview) { currentOnReorder(it) }
                        return@awaitEachGesture
                    }
                    val rect = state.rect(editingId)
                    val remove = Offset(rect.right - inset - cornerInset, rect.top + inset + cornerInset)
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
                            val bounds = currentLimits(widget, columnPx, rowPx)
                            val start = widget.colSpan to widget.rowSpan
                            var drag = Offset.Zero
                            while (true) {
                                val change = awaitPointerEvent(PointerEventPass.Initial).changes
                                    .firstOrNull { it.id == down.id } ?: break
                                // Read before consuming: a consumed change reports no movement.
                                drag += change.positionChange()
                                change.consume()
                                if (!change.pressed) break
                                // Each handle moves its own edge: left and top grow as the finger moves away.
                                val dx = when (edge) {
                                    Edge.LEFT -> -drag.x
                                    Edge.RIGHT -> drag.x
                                    else -> 0f
                                }
                                val dy = when (edge) {
                                    Edge.TOP -> -drag.y
                                    Edge.BOTTOM -> drag.y
                                    else -> 0f
                                }
                                val spans = bounds.clamp(
                                    ((start.first * columnPx + dx) / columnPx).roundToInt(),
                                    ((start.second * rowPx + dy) / rowPx).roundToInt(),
                                )
                                if (spans !=
                                    (preview.spans ?: start)
                                ) {
                                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                }
                                preview.spans = spans
                            }
                            preview.spans?.takeIf {
                                it != start
                            }?.let { currentOnResize(editingId, it.first, it.second) }
                            preview.spans = null
                        }

                        rect.contains(down.position) -> {
                            down.consume()
                            moveDrag(down.id, editingId, state, preview) { currentOnReorder(it) }
                        }

                        else -> {
                            // A touch anywhere else finishes editing, and does nothing more.
                            down.consume()
                            while (true) {
                                val change = awaitPointerEvent(PointerEventPass.Initial).changes
                                    .firstOrNull { it.id == down.id } ?: break
                                change.consume()
                                if (!change.pressed) break
                            }
                            currentOnEditing(null)
                        }
                    }
                }
            },
    ) { measurables, constraints ->
        val placeables = measurables.mapIndexed { index, measurable ->
            val (cols, rowSpan) = spansOf(order[index])
            measurable.measure(Constraints.fixed(cols * columnPx, rowSpan * rowPx))
        }
        layout(constraints.maxWidth, maxOf(rows * rowPx, minHeightPx)) {
            placeables.forEachIndexed { index, placeable ->
                val id = order[index]
                val dragged = preview.dragTopLeft.takeIf { id == editing }
                val cell = cells[index]
                if (dragged != null) {
                    placeable.place(dragged.x.roundToInt(), dragged.y.roundToInt(), zIndex = 1f)
                } else {
                    placeable.place(cell.column * columnPx, cell.row * rowPx)
                }
            }
        }
    }
}

/** The grid as the gesture handler reads it, kept current as it recomposes. */
private class GridState(
    val order: List<Int>,
    val editing: Int?,
    val rect: (Int) -> Rect,
    val pack: (List<Int>) -> List<WidgetCell>,
    val widgets: Map<Int, HomeWidget>,
    val columnPx: Int,
    val rowPx: Int,
)

/**
 * Moves widget [id] with the finger [pointer], reordering live: the widget takes whichever place in the order puts
 * it nearest where it's been dragged. Stores the new order on release.
 */
private suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.moveDrag(
    pointer: androidx.compose.ui.input.pointer.PointerId,
    id: Int,
    state: GridState,
    preview: EditPreview,
    onReorder: (List<Int>) -> Unit,
) {
    val start = state.order
    var topLeft = state.rect(id).topLeft
    var order = start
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
            (Offset((cell.column * state.columnPx).toFloat(), (cell.row * state.rowPx).toFloat()) - topLeft)
                .getDistanceSquared()
        }
        val next = others.toMutableList().apply { add(best, id) }
        if (next != order) {
            order = next
            preview.order = next
        }
    }
    preview.dragTopLeft = null
    if (order != start) onReorder(order)
    preview.order = null
}

/** The outline, remove button and four resize handles on the widget being edited. */
@Composable
private fun EditFrame(onRemove: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        // Drawn first, beneath the remove button: a border modifier on this box would draw over its children, and
        // the outline's corner runs right through the button.
        Box(Modifier.matchParentSize().border(StrokeWidth, OnWallpaper, MenuShape))
        val remove = stringResource(R.string.widget_remove)
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = HandleSize / 2 - CornerInset, y = -HandleSize / 2 + CornerInset)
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
        ResizeHandle(Modifier.align(Alignment.CenterStart).offset(x = -HandleTouch / 2))
        ResizeHandle(Modifier.align(Alignment.CenterEnd).offset(x = HandleTouch / 2))
        ResizeHandle(Modifier.align(Alignment.TopCenter).offset(y = -HandleTouch / 2))
        ResizeHandle(Modifier.align(Alignment.BottomCenter).offset(y = HandleTouch / 2))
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
            .border(StrokeWidth, OnWallpaper, MenuShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = GridUnit * 2),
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

/**
 * How far in from the outline's bounding corner, on each axis, the rounded outline's stroke crosses the corner's
 * diagonal: where the remove button centers, so it sits on the border rather than beside its curve.
 */
private val CornerInset = StrokeWidth / 2 + (MenuCornerRadius - StrokeWidth / 2) * (1 - 1 / sqrt(2f))
private val ResizeDotSize = GridUnit * 1.5f

/** Where a touch lands on a handle: 48dp across, around its center. */
private val HandleTouch = GridUnit * 6

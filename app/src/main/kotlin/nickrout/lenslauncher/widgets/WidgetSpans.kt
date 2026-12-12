package nickrout.lenslauncher.widgets

import android.appwidget.AppWidgetProviderInfo
import android.os.Build
import kotlin.math.ceil
import kotlin.math.roundToInt

/** A provider's size rules, in px, as [AppWidgetProviderInfo] gives them. */
data class WidgetSizeRules(
    val minWidth: Int,
    val minHeight: Int,
    val minResizeWidth: Int,
    val minResizeHeight: Int,
    /** 0 when there's no limit. */
    val maxResizeWidth: Int = 0,
    val maxResizeHeight: Int = 0,
    val resizeHorizontally: Boolean = true,
    val resizeVertically: Boolean = true,
    /** Cells wide on a launcher's grid (Android 12+), or 0 when not given. */
    val targetCellWidth: Int = 0,
)

/** The widgets page's grid as laid out: its [columns], and each column's and row's size in px. */
data class WidgetGridSize(val columns: Int, val columnPx: Int, val rowPx: Int)

/** The spans a widget can take: columns of the page's grid, and rows of its row height. */
data class SpanLimits(val minCols: Int, val maxCols: Int, val minRows: Int, val maxRows: Int) {
    fun clamp(cols: Int, rows: Int): Pair<Int, Int> = cols.coerceIn(minCols, maxCols) to rows.coerceIn(minRows, maxRows)
}

fun AppWidgetProviderInfo.sizeRules(): WidgetSizeRules {
    val s = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    return WidgetSizeRules(
        minWidth = minWidth,
        minHeight = minHeight,
        minResizeWidth = minResizeWidth.takeIf { it > 0 } ?: minWidth,
        minResizeHeight = minResizeHeight.takeIf { it > 0 } ?: minHeight,
        maxResizeWidth = if (s) maxResizeWidth else 0,
        maxResizeHeight = if (s) maxResizeHeight else 0,
        resizeHorizontally = resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0,
        resizeVertically = resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0,
        targetCellWidth = if (s) targetCellWidth else 0,
    )
}

/**
 * The spans a widget starts with: the cells it asks for on a launcher's grid (Android 12+), or as many columns as
 * its minimum width needs, and as many rows as its minimum height needs.
 */
fun WidgetSizeRules.defaultSpans(grid: WidgetGridSize): Pair<Int, Int> {
    val cols = if (targetCellWidth > 0) targetCellWidth else cellsFor(minWidth, grid.columnPx)
    val rows = cellsFor(minHeight, grid.rowPx)
    return limits(grid, cols.coerceIn(1, grid.columns) to rows).clamp(cols, rows)
}

/**
 * The spans a widget of these rules may be resized to. An axis it can't be resized along stays at [current]'s
 * span there; otherwise it's from the fewest columns or rows its minimum resize size fits in to as many as its
 * maximum allows, up to the grid's columns and [MAX_ROWS] rows.
 */
fun WidgetSizeRules.limits(grid: WidgetGridSize, current: Pair<Int, Int>): SpanLimits {
    val (cols, rows) = current
    val minCols = cellsFor(minResizeWidth, grid.columnPx).coerceIn(1, grid.columns)
    val maxCols = if (maxResizeWidth > 0) {
        (maxResizeWidth.toFloat() / grid.columnPx).roundToInt().coerceIn(minCols, grid.columns)
    } else {
        grid.columns
    }
    val minRows = cellsFor(minResizeHeight, grid.rowPx).coerceIn(1, MAX_ROWS)
    val maxRows = if (maxResizeHeight > 0) {
        (maxResizeHeight.toFloat() / grid.rowPx).roundToInt().coerceIn(minRows, MAX_ROWS)
    } else {
        MAX_ROWS
    }
    return SpanLimits(
        minCols = if (resizeHorizontally) minCols else cols,
        maxCols = if (resizeHorizontally) maxCols else cols,
        minRows = if (resizeVertically) minRows else rows,
        maxRows = if (resizeVertically) maxRows else rows,
    )
}

/** The fewest cells of [cellPx] that [px] fits in, at least one. */
private fun cellsFor(px: Int, cellPx: Int): Int = ceil(px.toFloat() / cellPx).toInt().coerceAtLeast(1)

/** The tallest a widget can be: eight 80dp rows fill most phones. */
const val MAX_ROWS = 8

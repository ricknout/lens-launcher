package nickrout.lenslauncher.widgets

import android.appwidget.AppWidgetProviderInfo
import android.os.Build
import kotlin.math.ceil
import kotlin.math.roundToInt
import nickrout.lenslauncher.data.widgets.WidgetLayout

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
 * The spans a widget starts with: full width if it's wide on a launcher's grid (three cells or more) or needs more
 * than one column, and as many rows as its minimum height needs.
 */
fun WidgetSizeRules.defaultSpans(columnPx: Int, rowPx: Int): Pair<Int, Int> {
    val cols = when {
        targetCellWidth >= WIDE_CELLS -> WidgetLayout.COLUMNS
        targetCellWidth > 0 -> 1
        minWidth > columnPx -> WidgetLayout.COLUMNS
        else -> 1
    }
    val rows = ceil(minHeight.toFloat() / rowPx).toInt().coerceAtLeast(1)
    return limits(columnPx, rowPx, cols to rows).clamp(cols, rows)
}

/**
 * The spans a widget of these rules may be resized to. An axis it can't be resized along stays at [current]'s
 * span there; otherwise it's from the fewest columns or rows its minimum resize size fits in to as many as its
 * maximum allows, up to [MAX_ROWS] rows.
 */
fun WidgetSizeRules.limits(columnPx: Int, rowPx: Int, current: Pair<Int, Int>): SpanLimits {
    val (cols, rows) = current
    val minCols = if (minResizeWidth > columnPx) WidgetLayout.COLUMNS else 1
    val maxCols = if (maxResizeWidth in 1 until columnPx * WidgetLayout.COLUMNS) 1 else WidgetLayout.COLUMNS
    val minRows = ceil(minResizeHeight.toFloat() / rowPx).toInt().coerceIn(1, MAX_ROWS)
    val maxRows = if (maxResizeHeight > 0) {
        (maxResizeHeight.toFloat() / rowPx).roundToInt().coerceIn(minRows, MAX_ROWS)
    } else {
        MAX_ROWS
    }
    return SpanLimits(
        minCols = if (resizeHorizontally) minCols else cols,
        maxCols = if (resizeHorizontally) maxOf(minCols, maxCols) else cols,
        minRows = if (resizeVertically) minRows else rows,
        maxRows = if (resizeVertically) maxRows else rows,
    )
}

/** Three cells is wide on a four- or five-column launcher grid. */
private const val WIDE_CELLS = 3

/** The tallest a widget can be: eight 80dp rows fill most phones. */
const val MAX_ROWS = 8

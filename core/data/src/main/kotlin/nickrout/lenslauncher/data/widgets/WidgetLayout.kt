package nickrout.lenslauncher.data.widgets

/** Where a widget sits in the widgets page's grid: its top row and its left column. */
data class WidgetCell(val row: Int, val column: Int)

/**
 * The widgets page's grid: [columnsFor] columns, rows of [ROW_HEIGHT_DP]. Widgets are packed in order, each into the
 * first gap that fits it, reading row by row, so widgets never overlap and there's nothing to resolve.
 */
object WidgetLayout {

    /** A phone's grid, as on a phone launcher's home screen. */
    const val MIN_COLUMNS = 4

    /** A large tablet's grid. */
    const val MAX_COLUMNS = 8

    /** Ten 8dp grid units. */
    const val ROW_HEIGHT_DP = 80

    /** One column for every 100dp of the screen's shorter side. */
    private const val COLUMN_DP = 100

    /**
     * The grid's columns on a screen whose shorter side is [smallestWidthDp]: 4 on phones, 6 on 7-inch tablets and 8
     * on 10-inch ones. It's the same in both orientations, so widgets keep their spans as the screen turns.
     */
    fun columnsFor(smallestWidthDp: Int): Int = (smallestWidthDp / COLUMN_DP).coerceIn(MIN_COLUMNS, MAX_COLUMNS)

    /** Each widget's cell in a grid of [columns], for widgets of the given column and row spans, in order. */
    fun pack(spans: List<Pair<Int, Int>>, columns: Int): List<WidgetCell> {
        val taken = mutableSetOf<Pair<Int, Int>>()
        return spans.map { (colSpan, rowSpan) ->
            val cols = colSpan.coerceIn(1, columns)
            val rows = rowSpan.coerceAtLeast(1)
            var row = 0
            var cell: WidgetCell? = null
            while (cell == null) {
                for (column in 0..columns - cols) {
                    val fits = (row until row + rows).all { r ->
                        (column until column + cols).none { c -> (r to c) in taken }
                    }
                    if (fits) {
                        cell = WidgetCell(row, column)
                        break
                    }
                }
                if (cell == null) row++
            }
            for (r in cell.row until cell.row + rows) {
                for (c in cell.column until cell.column + cols) taken += r to c
            }
            cell
        }
    }

    /** How many rows [cells] of the given [spans] take up. */
    fun rowCount(spans: List<Pair<Int, Int>>, cells: List<WidgetCell>): Int =
        cells.zip(spans).maxOfOrNull { (cell, span) -> cell.row + span.second.coerceAtLeast(1) } ?: 0
}

package nickrout.lenslauncher.data.widgets

/** Where a widget sits in the widgets page's grid: its top row and its left column. */
data class WidgetCell(val row: Int, val column: Int)

/**
 * The widgets page's grid: [COLUMNS] columns, rows of [ROW_HEIGHT_DP]. Widgets are packed in order, each into the
 * first gap that fits it, reading row by row, so widgets never overlap and there's nothing to resolve.
 */
object WidgetLayout {

    const val COLUMNS = 2

    /** Ten 8dp grid units. */
    const val ROW_HEIGHT_DP = 80

    /** Each widget's cell, for widgets of the given column and row spans, in order. */
    fun pack(spans: List<Pair<Int, Int>>): List<WidgetCell> {
        val taken = mutableSetOf<Pair<Int, Int>>()
        return spans.map { (colSpan, rowSpan) ->
            val cols = colSpan.coerceIn(1, COLUMNS)
            val rows = rowSpan.coerceAtLeast(1)
            var row = 0
            var cell: WidgetCell? = null
            while (cell == null) {
                for (column in 0..COLUMNS - cols) {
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

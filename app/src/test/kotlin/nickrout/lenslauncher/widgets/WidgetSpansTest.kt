package nickrout.lenslauncher.widgets

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class WidgetSpansTest {

    private val column = 500
    private val row = 200

    @Test
    fun wideOnALauncherGrid_startsFullWidth() {
        val rules =
            WidgetSizeRules(
                minWidth = 200,
                minHeight = 300,
                minResizeWidth = 100,
                minResizeHeight = 100,
                targetCellWidth = 4,
            )
        assertThat(rules.defaultSpans(column, row)).isEqualTo(2 to 2)
    }

    @Test
    fun narrow_startsHalfWidth_andWithoutTargetCells_followsMinWidth() {
        assertThat(WidgetSizeRules(200, 100, 200, 100, targetCellWidth = 2).defaultSpans(column, row)).isEqualTo(1 to 1)
        assertThat(WidgetSizeRules(600, 100, 600, 100).defaultSpans(column, row)).isEqualTo(2 to 1)
    }

    @Test
    fun limits_followTheMinimumAndMaximumResizeSizes() {
        val rules = WidgetSizeRules(600, 300, 600, 250, maxResizeWidth = 0, maxResizeHeight = 700)
        assertThat(
            rules.limits(column, row, 2 to 2),
        ).isEqualTo(SpanLimits(minCols = 2, maxCols = 2, minRows = 2, maxRows = 4))
    }

    @Test
    fun anAxisThatCantResize_staysAtItsSpan() {
        val rules = WidgetSizeRules(100, 100, 100, 100, resizeHorizontally = false, resizeVertically = true)
        val limits = rules.limits(column, row, 1 to 3)
        assertThat(limits.minCols to limits.maxCols).isEqualTo(1 to 1)
        assertThat(limits.minRows to limits.maxRows).isEqualTo(1 to MAX_ROWS)
        assertThat(limits.clamp(2, 12)).isEqualTo(1 to MAX_ROWS)
    }
}

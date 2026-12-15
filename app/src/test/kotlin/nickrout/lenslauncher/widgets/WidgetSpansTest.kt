package nickrout.lenslauncher.widgets

import androidx.compose.ui.unit.IntSize
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class WidgetSpansTest {

    private val grid = WidgetGridSize(columns = 4, columnPx = 250, rowPx = 200)

    @Test
    fun withTargetCells_startsThatWide() {
        val rules =
            WidgetSizeRules(
                minWidth = 200,
                minHeight = 300,
                minResizeWidth = 100,
                minResizeHeight = 100,
                targetCellWidth = 3,
            )
        assertThat(rules.defaultSpans(grid)).isEqualTo(3 to 2)
    }

    @Test
    fun withoutTargetCells_followsTheMinimumSize() {
        assertThat(WidgetSizeRules(200, 100, 200, 100).defaultSpans(grid)).isEqualTo(1 to 1)
        assertThat(WidgetSizeRules(600, 100, 600, 100).defaultSpans(grid)).isEqualTo(3 to 1)
        assertThat(WidgetSizeRules(2000, 100, 2000, 100).defaultSpans(grid)).isEqualTo(4 to 1)
    }

    @Test
    fun limits_followTheMinimumAndMaximumResizeSizes() {
        val rules = WidgetSizeRules(600, 300, 600, 250, maxResizeWidth = 750, maxResizeHeight = 700)
        assertThat(rules.limits(grid, 3 to 2))
            .isEqualTo(SpanLimits(minCols = 3, maxCols = 3, minRows = 2, maxRows = 4))
        assertThat(WidgetSizeRules(100, 100, 100, 100).limits(grid, 1 to 1))
            .isEqualTo(SpanLimits(minCols = 1, maxCols = 4, minRows = 1, maxRows = MAX_ROWS))
    }

    @Test
    fun anAxisThatCantResize_staysAtItsSpan() {
        val rules = WidgetSizeRules(100, 100, 100, 100, resizeHorizontally = false, resizeVertically = true)
        val limits = rules.limits(grid, 1 to 3)
        assertThat(limits.minCols to limits.maxCols).isEqualTo(1 to 1)
        assertThat(limits.minRows to limits.maxRows).isEqualTo(1 to MAX_ROWS)
        assertThat(limits.clamp(2, 12)).isEqualTo(1 to MAX_ROWS)
    }

    @Test
    fun previewScale_isOneForAllWidgets_soAPageWideWidgetFillsTheRow() {
        val half = previewScale(IntSize(400, 200), pageWidth = 800, widthPx = 400, maxHeightPx = 1000)
        val full = previewScale(IntSize(800, 200), pageWidth = 800, widthPx = 400, maxHeightPx = 1000)
        assertThat(half).isEqualTo(0.5f)
        assertThat(full).isEqualTo(0.5f)
    }

    @Test
    fun previewScale_shrinksATallWidget_andNeverEnlarges() {
        assertThat(previewScale(IntSize(400, 1600), pageWidth = 800, widthPx = 400, maxHeightPx = 400)).isEqualTo(0.25f)
        assertThat(previewScale(IntSize(200, 100), pageWidth = 400, widthPx = 1000, maxHeightPx = 1000)).isEqualTo(1f)
    }
}

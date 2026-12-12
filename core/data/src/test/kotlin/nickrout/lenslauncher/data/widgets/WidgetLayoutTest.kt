package nickrout.lenslauncher.data.widgets

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class WidgetLayoutTest {

    private fun pack(vararg spans: Pair<Int, Int>) = WidgetLayout.pack(spans.toList(), columns = 4)

    @Test
    fun columns_growWithTheScreensShorterSide() {
        assertThat(WidgetLayout.columnsFor(360)).isEqualTo(4)
        assertThat(WidgetLayout.columnsFor(411)).isEqualTo(4)
        assertThat(WidgetLayout.columnsFor(600)).isEqualTo(6)
        assertThat(WidgetLayout.columnsFor(800)).isEqualTo(8)
        assertThat(WidgetLayout.columnsFor(1280)).isEqualTo(8)
    }

    @Test
    fun fullWidthWidgets_stackInOrder() {
        assertThat(pack(4 to 2, 4 to 1, 4 to 3))
            .containsExactly(WidgetCell(0, 0), WidgetCell(2, 0), WidgetCell(3, 0)).inOrder()
    }

    @Test
    fun narrowWidgets_fillRowsLeftToRight() {
        assertThat(pack(2 to 1, 1 to 1, 1 to 1, 2 to 1))
            .containsExactly(WidgetCell(0, 0), WidgetCell(0, 2), WidgetCell(0, 3), WidgetCell(1, 0)).inOrder()
    }

    @Test
    fun aLaterWidget_fillsTheFirstGapThatFits() {
        // A tall half beside a short half leaves a gap under the short one, which the last small widget fills.
        val spans = listOf(2 to 3, 2 to 1, 4 to 1, 2 to 2)
        val cells = WidgetLayout.pack(spans, columns = 4)
        assertThat(cells)
            .containsExactly(WidgetCell(0, 0), WidgetCell(0, 2), WidgetCell(3, 0), WidgetCell(1, 2)).inOrder()
        assertThat(WidgetLayout.rowCount(spans, cells)).isEqualTo(4)
    }

    @Test
    fun spansOutOfRange_areClamped() {
        assertThat(pack(9 to 0, 0 to 1)).containsExactly(WidgetCell(0, 0), WidgetCell(1, 0)).inOrder()
    }

    @Test
    fun noWidgets_noRows() {
        assertThat(WidgetLayout.rowCount(emptyList(), emptyList())).isEqualTo(0)
    }
}

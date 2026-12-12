package nickrout.lenslauncher.data.widgets

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class WidgetLayoutTest {

    private fun pack(vararg spans: Pair<Int, Int>) = WidgetLayout.pack(spans.toList())

    @Test
    fun fullWidthWidgets_stackInOrder() {
        assertThat(pack(2 to 2, 2 to 1, 2 to 3))
            .containsExactly(WidgetCell(0, 0), WidgetCell(2, 0), WidgetCell(3, 0)).inOrder()
    }

    @Test
    fun halfWidthWidgets_fillRowsLeftToRight() {
        assertThat(pack(1 to 1, 1 to 1, 1 to 1))
            .containsExactly(WidgetCell(0, 0), WidgetCell(0, 1), WidgetCell(1, 0)).inOrder()
    }

    @Test
    fun aLaterWidget_fillsTheFirstGapThatFits() {
        // A tall half beside a short half leaves a gap under the short one, which the last small widget fills.
        val spans = listOf(1 to 3, 1 to 1, 2 to 1, 1 to 2)
        val cells = WidgetLayout.pack(spans)
        assertThat(cells)
            .containsExactly(WidgetCell(0, 0), WidgetCell(0, 1), WidgetCell(3, 0), WidgetCell(1, 1)).inOrder()
        assertThat(WidgetLayout.rowCount(spans, cells)).isEqualTo(4)
    }

    @Test
    fun spansOutOfRange_areClamped() {
        assertThat(pack(5 to 0, 0 to 1)).containsExactly(WidgetCell(0, 0), WidgetCell(1, 0)).inOrder()
    }

    @Test
    fun noWidgets_noRows() {
        assertThat(WidgetLayout.rowCount(emptyList(), emptyList())).isEqualTo(0)
    }
}

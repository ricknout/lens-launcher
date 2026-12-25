package nickrout.lenslauncher.lens

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class WithinMenuTest {

    // A wide magnified app with its menu below it, narrower than the app, past an 8dp-ish gap.
    private val anchor = Rect(100f, 100f, 500f, 500f)
    private val items = listOf(Rect(200f, 530f, 400f, 580f), Rect(200f, 580f, 400f, 630f))

    private fun within(x: Float, y: Float) = withinMenu(Offset(x, y), anchor, items, edge = 10f, slop = 20f)

    @Test
    fun theAppTheMenuAndTheGapBetween_areWithin() {
        assertThat(within(120f, 120f)).isTrue()
        assertThat(within(300f, 600f)).isTrue()
        assertThat(within(300f, 515f)).isTrue()
    }

    @Test
    fun theMenusPadding_andATouchSlopPastIt_areWithin() {
        assertThat(within(300f, 640f)).isTrue()
        assertThat(within(415f, 600f)).isTrue()
    }

    @Test
    fun pastTheMenusEdgeByMoreThanTheSlop_isOut() {
        assertThat(within(300f, 665f)).isFalse()
        assertThat(within(425f, 600f)).isFalse()
    }

    @Test
    fun besideTheMenu_belowTheWideApp_isOut() {
        // Within a box around both, but on neither of them.
        assertThat(within(130f, 600f)).isFalse()
        assertThat(within(470f, 600f)).isFalse()
    }

    @Test
    fun aMenuAboveItsApp_hasTheGapBelowIt() {
        val above = listOf(Rect(200f, 20f, 400f, 70f))
        assertThat(withinMenu(Offset(300f, 85f), anchor, above, edge = 10f, slop = 20f)).isTrue()
        assertThat(withinMenu(Offset(450f, 40f), anchor, above, edge = 10f, slop = 20f)).isFalse()
    }
}

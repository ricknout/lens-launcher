package nickrout.lenslauncher.settings.components

import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Velocity
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import nickrout.lenslauncher.data.settings.ThemeMode
import nickrout.lenslauncher.theme.LensTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class SettingsScaffoldOverscrollTest {

    @get:Rule val compose = createComposeRule()

    /** Records the unconsumed drag that would become a stretch, like the platform effect. */
    private class RecordingOverscroll : OverscrollEffect {
        var stretched = Offset.Zero
        override val isInProgress: Boolean get() = stretched != Offset.Zero

        override fun applyToScroll(
            delta: Offset,
            source: NestedScrollSource,
            performScroll: (Offset) -> Offset,
        ): Offset {
            val consumed = performScroll(delta)
            stretched += delta - consumed
            return delta
        }

        override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) {
            val _ = performFling(velocity)
        }
    }

    private fun showShortList(effect: RecordingOverscroll) {
        compose.setContent {
            CompositionLocalProvider(
                LocalOverscrollFactory provides object : OverscrollFactory {
                    override fun createOverscrollEffect(): OverscrollEffect = effect
                    override fun equals(other: Any?) = other === this
                    override fun hashCode() = 0
                },
            ) {
                LensTheme(ThemeMode.LIGHT, dynamicColor = false) {
                    SettingsScaffold(title = "Short", onBack = null) {
                        items(3) { Text("Row $it") }
                    }
                }
            }
        }
    }

    @Test
    fun contentThatFits_stillStretchesWhenPulledDown() {
        val effect = RecordingOverscroll()
        showShortList(effect)
        compose.onRoot().performTouchInput { swipeDown(startY = centerY, endY = bottom) }
        assertThat(effect.stretched.y).isGreaterThan(0f)
    }

    @Test
    fun contentThatFits_stretchesAtTheBottomOnceTheAppBarHasCollapsed() {
        val effect = RecordingOverscroll()
        showShortList(effect)
        compose.onRoot().performTouchInput { swipeUp(startY = bottom - 10f, endY = top + 10f) }
        assertThat(effect.stretched.y).isLessThan(0f)
    }
}

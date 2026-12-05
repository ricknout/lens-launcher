package nickrout.lenslauncher.settings

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import nickrout.lenslauncher.data.settings.ThemeMode
import nickrout.lenslauncher.theme.LensTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Kept in its own class: the license list's background load is sensitive to state left by other tests. */
@RunWith(AndroidJUnit4::class)
class LicensesScreenTest {

    @get:Rule val compose = createComposeRule()

    @Test
    fun rendersGeneratedLibraryList() {
        compose.setContent { LensTheme(ThemeMode.LIGHT, dynamicColor = false) { LicensesScreen(onBack = {}) } }
        // The list is parsed on a background thread (wall-clock time) and applied on the next frame (test clock).
        var loaded = false
        repeat(100) {
            if (loaded) return@repeat
            Thread.sleep(50)
            compose.mainClock.advanceTimeBy(50)
            loaded = compose.onAllNodesWithText("Apache License 2.0", useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        assertThat(loaded).isTrue()
    }
}

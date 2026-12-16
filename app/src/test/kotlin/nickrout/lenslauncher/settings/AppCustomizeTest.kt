package nickrout.lenslauncher.settings

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import nickrout.lenslauncher.data.apps.AppEntry
import nickrout.lenslauncher.data.apps.IconChange
import nickrout.lenslauncher.data.settings.ThemeMode
import nickrout.lenslauncher.fakeApp
import nickrout.lenslauncher.settings.components.AppCustomizeContent
import nickrout.lenslauncher.settings.pro.ProFeature
import nickrout.lenslauncher.theme.LensTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class AppCustomizeTest {

    @get:Rule val compose = createComposeRule()

    private val camera = AppEntry(fakeApp(0, "Camera"))

    private fun themed(content: @Composable () -> Unit) {
        compose.setContent { LensTheme(ThemeMode.LIGHT, dynamicColor = false, content = content) }
    }

    private fun sheet(
        entry: AppEntry = camera,
        onSave: suspend (String?, IconChange) -> Boolean = { _, _ -> true },
        onDone: () -> Unit = {},
    ) = themed {
        AppCustomizeContent(
            entry,
            onSave = onSave,
            previewIcon = { _, _ -> null },
            onDone = onDone,
            modifier = Modifier.background(MaterialTheme.colorScheme.background),
        )
    }

    @Test
    fun save_renamesAndKeepsTheIcon() {
        var saved: Pair<String?, IconChange>? = null
        var done = false
        sheet(onSave = { label, icon -> true.also { saved = label to icon } }, onDone = { done = true })
        compose.onNodeWithContentDescription("Name").performTextReplacement("Snaps")
        compose.onNodeWithText("5/30").assertExists()
        compose.onNodeWithText("Save").performClick()
        compose.waitForIdle()
        assertThat(saved).isEqualTo("Snaps" to IconChange.Keep)
        assertThat(done).isTrue()
    }

    @Test
    fun name_stopsAtThirtyCharacters() {
        sheet()
        compose.onNodeWithContentDescription("Name").performTextReplacement("x".repeat(40))
        compose.onNodeWithText("30/30").assertExists()
    }

    @Test
    fun customIcon_canGoBackToTheAppsOwn() {
        var saved: IconChange? = null
        sheet(entry = camera.copy(customIcon = true), onSave = { _, icon -> true.also { saved = icon } })
        compose.onNodeWithText("Use app's icon").performClick()
        compose.onNodeWithText("Use app's icon").assertDoesNotExist()
        compose.onNodeWithText("Save").performClick()
        compose.waitForIdle()
        assertThat(saved).isEqualTo(IconChange.Reset)
    }

    @Test
    fun ownIcon_offersNoReset() {
        sheet()
        compose.onNodeWithText("Use app's icon").assertDoesNotExist()
    }

    @Test
    fun failedSave_explainsAndStaysOpen() {
        var done = false
        sheet(onSave = { _, _ -> false }, onDone = { done = true })
        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithText("That image couldn't be used. Try another one.").assertExists()
        assertThat(done).isFalse()
    }

    @Test
    fun menu_customizeWithoutPro_opensPro() {
        var locked: ProFeature? = null
        themed {
            AppsScreen(
                state = AppsUiState(loading = false, apps = listOf(camera), proOffered = true, proLocked = true),
                onQueryChange = {},
                onVisibleChange = { _, _ -> },
                onShowAll = {},
                onSortTypeChange = {},
                onAppInfo = {},
                onUninstall = {},
                onBack = {},
                onLocked = { locked = it },
            )
        }
        compose.onNodeWithContentDescription("More options").performClick()
        // Customize and Lock each carry a chip.
        compose.onAllNodesWithText("Pro").assertCountEquals(2)
        compose.onNodeWithText("Customize").performClick()
        assertThat(locked).isEqualTo(ProFeature.CUSTOMIZE_APPS)
    }

    @Test
    fun menu_customizeNotOffered_isntListed() {
        themed {
            AppsScreen(
                state = AppsUiState(loading = false, apps = listOf(camera)),
                onQueryChange = {},
                onVisibleChange = { _, _ -> },
                onShowAll = {},
                onSortTypeChange = {},
                onAppInfo = {},
                onUninstall = {},
                onBack = {},
            )
        }
        compose.onNodeWithContentDescription("More options").performClick()
        compose.onNodeWithText("App info").assertExists()
        compose.onNodeWithText("Customize").assertDoesNotExist()
    }

    @Test
    fun screenshot_customize() {
        sheet(entry = camera.copy(customLabel = "Snaps"))
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_customize.png")
    }
}

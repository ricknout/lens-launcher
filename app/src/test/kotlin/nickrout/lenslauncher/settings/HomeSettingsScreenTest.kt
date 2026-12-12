package nickrout.lenslauncher.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.data.settings.ThemeMode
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
class HomeSettingsScreenTest {

    @get:Rule val compose = createComposeRule()

    private var settings = LauncherSettings()
    private var locked: ProFeature? = null

    private fun screen(proLocked: Boolean, initial: LauncherSettings = LauncherSettings()) {
        settings = initial
        compose.setContent {
            Themed {
                HomeSettingsScreen(
                    settings = settings,
                    proLocked = proLocked,
                    onUpdate = { settings = it(settings) },
                    onLocked = { locked = it },
                    onBack = {},
                )
            }
        }
    }

    @Composable
    private fun Themed(content: @Composable () -> Unit) =
        LensTheme(ThemeMode.LIGHT, dynamicColor = false, content = content)

    @Test
    fun withoutPro_theMenuRowOpensPro() {
        screen(proLocked = true)
        compose.onAllNodesWithText("Pro").assertCountEquals(2)
        compose.onNodeWithText("Hold delay").assertDoesNotExist()
        compose.onNodeWithText("Hold for app menu").performClick()
        assertThat(locked).isEqualTo(ProFeature.LENS_APP_MENU)
    }

    @Test
    fun withoutPro_theWidgetsPageRowOpensPro() {
        screen(proLocked = true)
        compose.onNodeWithText("Widgets page").performClick()
        assertThat(locked).isEqualTo(ProFeature.WIDGETS)
    }

    @Test
    fun withPro_theWidgetsPageTurnsOn() {
        screen(proLocked = false)
        compose.onNodeWithText("Widgets page").performClick()
        assertThat(settings.widgetsPage).isTrue()
    }

    @Test
    fun withPro_theMenuTurnsOff_andTheDelayGoesWithIt() {
        screen(proLocked = false)
        compose.onNodeWithText("Hold delay").assertExists()
        compose.onNodeWithText("Hold for app menu").performClick()
        assertThat(settings.lensAppMenu).isFalse()
        assertThat(locked).isNull()
    }

    @Test
    fun screenshot_home() {
        screen(proLocked = false)
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_home_category.png")
    }

    @Test
    fun screenshot_home_locked() {
        screen(proLocked = true)
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_home_category_locked.png")
    }
}

package nickrout.lenslauncher.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import nickrout.lenslauncher.data.settings.BackgroundMode
import nickrout.lenslauncher.data.settings.GroupingType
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
    private var resets = 0

    private fun screen(
        proLocked: Boolean,
        initial: LauncherSettings = LauncherSettings(),
        notificationsAvailable: Boolean = true,
        googleAvailable: Boolean = true,
    ) {
        settings = initial
        compose.setContent {
            Themed {
                HomeSettingsScreen(
                    settings = settings,
                    proLocked = proLocked,
                    onUpdate = { settings = it(settings) },
                    onLocked = { locked = it },
                    onBack = {},
                    onReset = { resets++ },
                    notificationsAvailable = notificationsAvailable,
                    googleAvailable = googleAvailable,
                )
            }
        }
    }

    @Composable
    private fun Themed(content: @Composable () -> Unit) =
        LensTheme(ThemeMode.LIGHT, dynamicColor = false, content = content)

    @Test
    fun searchAndGestures_switchOn() {
        screen(proLocked = false)
        compose.onNodeWithText("Search button").performClick()
        compose.onNodeWithText("Settings button").performClick()
        // Below the Gestures heading, further down than the page shows at once.
        for (title in listOf(
            "Google button",
            "Swipe up to search",
            "Swipe down for notifications",
            "Swipe right for Google",
        )) {
            compose.onNode(hasScrollAction()).performScrollToNode(hasText(title))
            compose.onNodeWithText(title).performClick()
        }
        assertThat(settings.searchButton).isTrue()
        assertThat(settings.settingsButton).isTrue()
        assertThat(settings.swipeUpToSearch).isTrue()
        assertThat(settings.swipeDownForNotifications).isTrue()
        assertThat(settings.googleButton).isTrue()
        assertThat(settings.swipeRightForGoogle).isTrue()
    }

    @Test
    fun google_withoutPro_opensPro() {
        screen(proLocked = true)
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Swipe right for Google"))
        compose.onNodeWithText("Swipe right for Google").performClick()
        assertThat(locked).isEqualTo(ProFeature.GESTURES)
        assertThat(settings.swipeRightForGoogle).isFalse()
    }

    @Test
    fun google_isOnlyOfferedWithTheGoogleApp() {
        screen(proLocked = false, googleAvailable = false)
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Swipe down for notifications"))
        compose.onNodeWithText("Google button").assertDoesNotExist()
        compose.onNodeWithText("Swipe right for Google").assertDoesNotExist()
    }

    /** Shading isn't Pro: it switches off without it. */
    @Test
    fun wallpaperShading_switchesOff_withoutPro() {
        screen(proLocked = true)
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Wallpaper shading"))
        compose.onNodeWithText("Wallpaper shading").performClick()
        assertThat(settings.wallpaperScrim).isFalse()
        assertThat(locked).isNull()
    }

    @Test
    fun wallpaperShading_onABackgroundColor_isDisabled() {
        screen(proLocked = false, initial = LauncherSettings(background = BackgroundMode.COLOR))
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Wallpaper shading"))
        compose.onNodeWithText("Wallpaper shading").assertIsNotEnabled()
    }

    @Test
    fun searchAndGestures_withoutPro_openPro() {
        screen(proLocked = true)
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Swipe up to search"))
        compose.onNodeWithText("Swipe up to search").performClick()
        assertThat(locked).isEqualTo(ProFeature.GESTURES)
        assertThat(settings.swipeUpToSearch).isFalse()
    }

    @Test
    fun swipeForNotifications_isOnlyOfferedWhereAndroidAllowsIt() {
        screen(proLocked = false, notificationsAvailable = false)
        compose.onNode(hasScrollAction()).performScrollToNode(hasText("Swipe up to search"))
        compose.onNodeWithText("Swipe up to search").assertExists()
        compose.onNodeWithText("Swipe down for notifications").assertDoesNotExist()
    }

    @Test
    fun reset_atDefaults_isDisabled() {
        screen(proLocked = false)
        compose.onNodeWithContentDescription("Reset to defaults").assertIsNotEnabled()
    }

    @Test
    fun reset_asksFirst_andOnlyResetsOnceConfirmed() {
        screen(proLocked = false, initial = LauncherSettings(widgetsPage = true))
        compose.onNodeWithContentDescription("Reset to defaults").performClick()
        compose.onNodeWithText("Reset to defaults?").assertExists()
        compose.onNodeWithText("Cancel").performClick()
        assertThat(resets).isEqualTo(0)
        compose.onNodeWithText("Reset to defaults?").assertDoesNotExist()

        compose.onNodeWithContentDescription("Reset to defaults").performClick()
        compose.onNodeWithText("Reset").performClick()
        assertThat(resets).isEqualTo(1)
    }

    @Test
    fun screenshot_resetDialog() {
        screen(proLocked = false, initial = LauncherSettings(widgetsPage = true))
        compose.onNodeWithContentDescription("Reset to defaults").performClick()
        compose.onNode(isDialog()).captureRoboImage("src/test/screenshots/settings_reset_dialog.png")
    }

    /** Tall enough to show every row at once, so every chip is there to count. */
    @Test
    @Config(qualifiers = "w411dp-h1200dp-xhdpi")
    fun withoutPro_theMenuRowOpensPro() {
        screen(proLocked = true)
        // A chip on each row: widgets page, app menu, the Google, search and settings buttons, and the three swipes.
        compose.onAllNodesWithText("Pro").assertCountEquals(8)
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
    fun theHoldDelay_alwaysShows_theSame() {
        screen(proLocked = true, initial = LauncherSettings(lensAppMenu = false))
        compose.onNodeWithText("Hold delay").assertExists()
        compose.onNodeWithText("Before an app menu or group opens").assertExists()
    }

    @Test
    fun groups_offerGroupingSingleApps_offByDefault() {
        screen(proLocked = true, initial = LauncherSettings(grouping = GroupingType.FIRST_LETTER))
        compose.onNodeWithText("Group single apps").performClick()
        assertThat(settings.groupSingleApps).isTrue()
    }

    @Test
    fun noGroups_noGroupingSingleApps() {
        screen(proLocked = false)
        compose.onNodeWithText("Group single apps").assertDoesNotExist()
    }

    @Test
    fun withPro_theMenuTurnsOff() {
        screen(proLocked = false)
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

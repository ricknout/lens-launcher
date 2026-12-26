package nickrout.lenslauncher.settings

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import nickrout.lenslauncher.data.pro.ProState
import nickrout.lenslauncher.data.settings.ThemeMode
import nickrout.lenslauncher.settings.pro.ProFeature
import nickrout.lenslauncher.settings.pro.ProScreen
import nickrout.lenslauncher.settings.pro.ProSheetContent
import nickrout.lenslauncher.settings.pro.ProUiState
import nickrout.lenslauncher.theme.InverseLensTheme
import nickrout.lenslauncher.theme.LensTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class ProScreensTest {

    @get:Rule val compose = createComposeRule()

    private val free = ProUiState(ProState.FREE, price = "$2.99", purchasable = true, promptSnoozed = false)

    private fun themed(dark: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent {
            LensTheme(if (dark) ThemeMode.DARK else ThemeMode.LIGHT, dynamicColor = false, content = content)
        }
    }

    private fun home(isDefaultHome: Boolean, pro: ProUiState?, onShowPro: () -> Unit = {}, onSnooze: () -> Unit = {}) =
        themed {
            SettingsHomeScreen(
                isDefaultHome = isDefaultHome,
                onSetDefaultHome = {},
                onShowApps = {},
                onNavigate = {},
                pro = pro,
                onShowPro = onShowPro,
                onSnoozeProPrompt = onSnooze,
            )
        }

    private fun scrollTo(text: String) {
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(text))
    }

    @Test
    fun home_proPrompt_onlyOnceLensIsHome() {
        home(isDefaultHome = false, pro = free)
        compose.onNodeWithText("Set as home app").assertExists()
        compose.onNodeWithText("See Pro").assertDoesNotExist()
    }

    @Test
    fun home_proPrompt_opensProAndSnoozes() {
        var shown = false
        var snoozed = false
        home(isDefaultHome = true, pro = free, onShowPro = { shown = true }, onSnooze = { snoozed = true })
        compose.onNodeWithText("See Pro").performClick()
        compose.onNodeWithText("Not now").performClick()
        assertThat(shown).isTrue()
        assertThat(snoozed).isTrue()
    }

    @Test
    fun home_proPrompt_hiddenWhenSnoozedOrOwned() {
        home(isDefaultHome = true, pro = free.copy(promptSnoozed = true))
        compose.onNodeWithText("See Pro").assertDoesNotExist()
        compose.onNodeWithText("Pro").assertExists()
    }

    @Test
    fun home_noProAnywhere_whenNotOffered() {
        home(isDefaultHome = true, pro = null)
        compose.onNodeWithText("Pro").assertDoesNotExist()
        compose.onNodeWithText("See Pro").assertDoesNotExist()
    }

    @Test
    fun pro_buysAtThePrice() {
        var bought = false
        themed { ProScreen(free, onPurchase = { bought = true }, onRestore = {}, onBack = {}) }
        compose.onNodeWithText("Unlock Pro for $2.99").assertIsDisplayed().performClick()
        assertThat(bought).isTrue()
    }

    @Test
    fun pro_owned_offersNothingToBuy() {
        themed { ProScreen(free.copy(state = ProState.PRO), onPurchase = {}, onRestore = {}, onBack = {}) }
        compose.onNodeWithText("Unlock Pro for $2.99").assertDoesNotExist()
        compose.onNodeWithText("Restore purchase").assertDoesNotExist()
    }

    @Test
    fun pro_owned_showsUnlocked() {
        themed { ProScreen(free.copy(state = ProState.PRO), {}, {}, {}) }
        compose.onNodeWithContentDescription("Unlocked").assertExists()
    }

    @Test
    fun pro_free_hasNoUnlockedCheck() {
        themed { ProScreen(free, {}, {}, {}) }
        compose.onNodeWithContentDescription("Unlocked").assertDoesNotExist()
    }

    @Test
    fun home_proOwned_saysUnlocked() {
        home(isDefaultHome = true, pro = free.copy(state = ProState.PRO))
        scrollTo("Unlocked")
        compose.onNodeWithText("Unlocked").assertIsDisplayed()
    }

    @Test
    fun screenshot_home_proOwned() {
        home(isDefaultHome = true, pro = free.copy(state = ProState.PRO))
        scrollTo("Unlocked")
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_home_pro_owned.png")
    }

    @Test
    fun pro_withoutPlay_explainsInsteadOfOfferingToBuy() {
        themed { ProScreen(free.copy(purchasable = false, price = null), {}, {}, {}) }
        compose.onNodeWithText("Pro can't be bought on this device right now. It needs the Google Play Store.")
            .assertExists()
        compose.onNodeWithText("Restore purchase").assertExists()
    }

    @Test
    fun sheet_leadsWithTheFeatureThatOpenedIt() {
        themed { ProSheetContent(free, {}, {}, onClose = {}, first = ProFeature.LOCKED_APPS) }
        val locked = compose.onNodeWithText("Locked apps").getBoundsInRoot().top
        val widgets = compose.onNodeWithText("Widgets page").getBoundsInRoot().top
        assertThat(locked).isLessThan(widgets)
    }

    @Test
    fun sheet_closesFromItsCloseButton_withNoNotNow() {
        var closed = false
        themed { ProSheetContent(free, {}, {}, onClose = { closed = true }) }
        compose.onNodeWithText("Not now").assertDoesNotExist()
        compose.onNodeWithContentDescription("Close").performClick()
        assertThat(closed).isTrue()
    }

    @Test
    fun screenshot_home_proPrompt() {
        home(isDefaultHome = true, pro = free)
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_home_pro_prompt.png")
    }

    @Test
    fun screenshot_pro() {
        themed { ProScreen(free, {}, {}, {}) }
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_pro.png")
    }

    @Test
    fun screenshot_pro_owned_dark() {
        themed(dark = true) { ProScreen(free.copy(state = ProState.PRO), {}, {}, {}) }
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_pro_owned_dark.png")
    }

    @Test
    fun screenshot_pro_pending() {
        themed { ProScreen(free.copy(state = ProState.PENDING), {}, {}, {}) }
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_pro_pending.png")
    }

    @Test
    fun screenshot_proSheet() {
        themed {
            InverseLensTheme {
                ProSheetContent(
                    free,
                    {},
                    {},
                    onClose = {},
                    first = ProFeature.LOCKED_APPS,
                    modifier = Modifier.background(MaterialTheme.colorScheme.background),
                )
            }
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_pro_sheet.png")
    }
}

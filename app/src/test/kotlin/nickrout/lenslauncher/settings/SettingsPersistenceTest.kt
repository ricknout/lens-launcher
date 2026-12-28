package nickrout.lenslauncher.settings

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertWithMessage
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import nickrout.lenslauncher.FakeAppRepository
import nickrout.lenslauncher.FakeHomeRole
import nickrout.lenslauncher.FakeIconPackRepository
import nickrout.lenslauncher.FakeSettingsRepository
import nickrout.lenslauncher.data.settings.DataStoreSettingsRepository
import nickrout.lenslauncher.data.settings.ThemeMode
import nickrout.lenslauncher.theme.LensTheme
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class SettingsPersistenceTest {

    @get:Rule val compose = createComposeRule()

    private val repository = FakeSettingsRepository()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private fun iconSizeSlider() = compose.onNodeWithContentDescription("Icon size")

    private fun sliderValue(): Float = iconSizeSlider().fetchSemanticsNode().config
        .getOrNull(SemanticsProperties.ProgressBarRangeInfo)!!.current

    @Test
    fun iconSize_survivesLeavingAndReturning_repeatedly() {
        val viewModel =
            SettingsViewModel(repository, FakeHomeRole(isDefault = true), FakeIconPackRepository(), FakeAppRepository())
        compose.setContent {
            LensTheme(ThemeMode.LIGHT, dynamicColor = false) {
                SettingsApp(settingsViewModel = viewModel, onSetDefaultHome = {}, onShowApps = {}, onExit = {})
            }
        }
        for (size in listOf(30f, 42f, 25f, 50f, 12f)) {
            compose.onNodeWithText("Lens").performClick()
            iconSizeSlider().performSemanticsAction(SemanticsActions.SetProgress) { val _ = it(size) }
            compose.waitForIdle()
            assertWithMessage("stored after setting $size").that(repository.settings.value.iconSizeDp).isEqualTo(size)
            compose.onNodeWithContentDescription("Back").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Lens").performClick()
            compose.waitForIdle()
            assertWithMessage("slider after returning ($size)").that(sliderValue()).isEqualTo(size)
            assertWithMessage(
                "stored after returning ($size)",
            ).that(repository.settings.value.iconSizeDp).isEqualTo(size)
            compose.onNodeWithContentDescription("Back").performClick()
            compose.waitForIdle()
        }
    }

    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun iconSize_survivesRealDataStoreAndSwipes() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val store = PreferenceDataStoreFactory.create(scope = scope) {
            File(tmp.root, "settings.preferences_pb")
        }
        val real = DataStoreSettingsRepository(store)
        val viewModel =
            SettingsViewModel(real, FakeHomeRole(isDefault = true), FakeIconPackRepository(), FakeAppRepository())
        compose.setContent {
            LensTheme(ThemeMode.LIGHT, dynamicColor = false) {
                SettingsApp(settingsViewModel = viewModel, onSetDefaultHome = {}, onShowApps = {}, onExit = {})
            }
        }
        fun stored() = kotlinx.coroutines.runBlocking { real.settings.first().iconSizeDp }
        repeat(6) { round ->
            compose.waitUntil(5_000) {
                compose.onAllNodes(hasText("Lens")).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Lens").performClick()
            compose.waitUntil(5_000) {
                compose.onAllNodes(
                    hasContentDescription("Icon size"),
                ).fetchSemanticsNodes().isNotEmpty()
            }
            iconSizeSlider().performTouchInput {
                if (round % 2 ==
                    0
                ) {
                    swipeRight(startX = centerX, endX = right * 0.9f)
                } else {
                    swipeLeft(centerX, left + 10f)
                }
            }
            val shown = sliderValue()
            compose.waitUntil(5_000) { stored() == shown }
            compose.onNodeWithContentDescription("Back").performClick()
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(1_000)
            compose.onNodeWithText("Lens").performClick()
            compose.waitForIdle()
            assertWithMessage("round $round slider after returning").that(sliderValue()).isEqualTo(shown)
            assertWithMessage("round $round stored").that(stored()).isEqualTo(shown)
            compose.onNodeWithContentDescription("Back").performClick()
            compose.mainClock.advanceTimeBy(1_000)
        }
        scope.cancel()
    }

    @Test
    fun tappingTheTopRightActionDuringTheBackTransition_doesNotResetTheLeavingScreen() {
        var showedApps = 0
        val viewModel =
            SettingsViewModel(repository, FakeHomeRole(isDefault = true), FakeIconPackRepository(), FakeAppRepository())
        compose.setContent {
            LensTheme(ThemeMode.LIGHT, dynamicColor = false) {
                SettingsApp(
                    settingsViewModel = viewModel,
                    onSetDefaultHome = {},
                    onShowApps = { showedApps++ },
                    onExit = {},
                )
            }
        }
        compose.onNodeWithText("Lens").performClick()
        compose.waitForIdle()
        iconSizeSlider().performSemanticsAction(SemanticsActions.SetProgress) { val _ = it(30f) }
        compose.waitForIdle()
        val topRight = compose.onRoot().fetchSemanticsNode().boundsInRoot.let { Offset(it.right - 60f, 70f) }

        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitForIdle() // lets the back stack change reach composition, as the next frame would on a device
        compose.mainClock.advanceTimeBy(150) // mid crossfade
        compose.onRoot().performTouchInput { click(topRight) }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        assertWithMessage("icon size after tapping top right").that(repository.settings.value.iconSizeDp).isEqualTo(30f)
    }
}

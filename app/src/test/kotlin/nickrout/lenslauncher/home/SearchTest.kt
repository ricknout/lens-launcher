package nickrout.lenslauncher.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import nickrout.lenslauncher.data.apps.AppEntry
import nickrout.lenslauncher.data.settings.BackgroundMode
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.data.settings.ThemeMode
import nickrout.lenslauncher.fakeApp
import nickrout.lenslauncher.lens.LensItem
import nickrout.lenslauncher.theme.LensTheme
import nickrout.lenslauncher.widgets.LocalWallpaperContent
import nickrout.lenslauncher.widgets.WallpaperContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class SearchTest {

    @get:Rule val compose = createComposeRule()

    private val items = (0 until 30).map { i -> fakeApp(i).let { LensItem(it.key, it.label, it.icon) } }
    private val opened = mutableListOf<String>()
    private var searchShown: String? = null
    private var settingsOpened = 0
    private var notificationsOpened = 0
    private var googleOpened = 0
    private val shown = mutableListOf<String>()
    private val hidden = mutableListOf<String>()

    /** App 29 is hidden: it's not on the lens, but search finds it. */
    private val visible = items.dropLast(1)

    /** Home with search on, holding whether it's open as the activity does. */
    private fun home(
        searchButton: Boolean = true,
        settingsButton: Boolean = false,
        googleButton: Boolean = false,
        swipeRight: Boolean = false,
        widgetsPage: Boolean = false,
        swipes: Boolean = false,
        onBackground: WallpaperContent? = null,
        background: Color = Color(0xFF263238),
        open: String? = null,
        opens: Boolean = true,
        appMenu: Boolean = false,
        settings: LauncherSettings = LauncherSettings(),
        theme: ThemeMode = ThemeMode.DARK,
    ) {
        compose.setContent {
            var search by remember { mutableStateOf(open) }
            searchShown = search
            LensTheme(theme, dynamicColor = false) {
                // As the activity does: the theme's light or dark, whichever reads on the background.
                val content = onBackground ?: rememberWallpaperContent(background)
                CompositionLocalProvider(LocalWallpaperContent provides content) {
                    Box(Modifier.fillMaxSize().background(background)) {
                        HomeScreen(
                            state = HomeUiState(
                                loading = false,
                                items = visible,
                                searchItems = items,
                                widgetsPage = widgetsPage,
                                searchButton = searchButton,
                                settingsButton = settingsButton,
                                googleButton = googleButton,
                                swipeRightForGoogle = swipeRight,
                                googleKey = if (googleButton || swipeRight) items[0].key else null,
                                swipeUpToSearch = swipes,
                                swipeDownForNotifications = swipes,
                                appMenu = appMenu,
                                settings = settings,
                                // App 29 is the hidden one.
                                entries = (0 until 30).associate { i ->
                                    fakeApp(i).let { it.key to AppEntry(it, hidden = i == 29) }
                                },
                            ),
                            menu = HomeMenuActions(onShow = { shown += it.id }, onHide = { hidden += it.id }),
                            onLaunch = { _, _ -> },
                            search = search,
                            onSearchChange = { search = it },
                            onSearchOpen = { item -> opens.also { opened += item.label } },
                            onSettings = { settingsOpened++ },
                            onNotifications = { notificationsOpened++ },
                            onGoogle = { googleOpened++ },
                        )
                    }
                }
            }
        }
    }

    @Test
    fun searchButton_withoutTheWidgetsPage_showsAloneAndOpensSearch() {
        home(searchButton = true, widgetsPage = false)
        compose.onNodeWithContentDescription("Lens").assertDoesNotExist()
        compose.onNodeWithContentDescription("Search apps").performClick()
        compose.waitForIdle()
        assertThat(searchShown).isEqualTo("")
        compose.onNodeWithText("App 0").assertExists()
    }

    @Test
    fun searchButton_followsThePages() {
        home(searchButton = true, widgetsPage = true)
        compose.onNodeWithContentDescription("Lens").assertExists()
        compose.onNodeWithContentDescription("Widgets").assertExists()
        compose.onNodeWithContentDescription("Search apps").assertExists()
    }

    @Test
    fun search_findsHiddenApps() {
        home(open = "App 29")
        // The field holds the query too; the result is the last match.
        compose.onAllNodesWithText("App 29").onLast().performClick()
        compose.waitForIdle()
        assertThat(opened).containsExactly("App 29")
    }

    @Test
    fun settingsButton_showsAlone_andOpensSettings() {
        home(searchButton = false, settingsButton = true)
        compose.onNodeWithContentDescription("Lens").assertDoesNotExist()
        compose.onNodeWithContentDescription("Settings").performClick()
        assertThat(settingsOpened).isEqualTo(1)
    }

    @Test
    fun googleButton_comesBeforeThePages_andOpensGoogle() {
        home(searchButton = true, widgetsPage = true, googleButton = true)
        val google = compose.onNodeWithContentDescription("Google").fetchSemanticsNode().boundsInRoot
        val lens = compose.onNodeWithContentDescription("Lens").fetchSemanticsNode().boundsInRoot
        assertThat(google.right).isAtMost(lens.left)
        compose.onNodeWithContentDescription("Google").performClick()
        assertThat(googleOpened).isEqualTo(1)
    }

    @Test
    fun googleButton_isOnlyThereWhenOn() {
        home(searchButton = true, widgetsPage = true)
        compose.onNodeWithContentDescription("Google").assertDoesNotExist()
    }

    @Test
    fun twoFingersRight_onTheLens_openGoogle() {
        home(widgetsPage = true, swipeRight = true)
        twoFingerDrag(dx = 600f)
        assertThat(googleOpened).isEqualTo(1)
        compose.onNodeWithContentDescription("Lens").assertIsSelected()
    }

    /** Without the widgets page, there are no pages, but the lens still pulls right into Google. */
    @Test
    fun twoFingersRight_withoutTheWidgetsPage_openGoogle() {
        home(searchButton = false, swipeRight = true)
        twoFingerDrag(dx = 600f)
        assertThat(googleOpened).isEqualTo(1)
    }

    @Test
    fun twoFingersRight_fromTheWidgetsPage_onlyReturnToTheLens() {
        home(widgetsPage = true, swipeRight = true)
        twoFingerDrag(dx = -600f)
        twoFingerDrag(dx = 600f)
        compose.onNodeWithContentDescription("Lens").assertIsSelected()
        assertThat(googleOpened).isEqualTo(0)
    }

    @Test
    fun twoFingersRight_aShortSlowPull_onlyStretches() {
        home(widgetsPage = true, swipeRight = true)
        compose.onRoot().performTouchInput {
            down(0, center)
            down(1, center + Offset(120f, 0f))
            repeat(10) {
                advanceEventTime(100)
                updatePointerBy(0, Offset(8f, 0f))
                updatePointerBy(1, Offset(8f, 0f))
                move()
            }
            up(0)
            up(1)
        }
        compose.waitForIdle()
        assertThat(googleOpened).isEqualTo(0)
    }

    @Test
    fun twoFingersRight_withTheSwipeOff_doNothing() {
        home(widgetsPage = true)
        twoFingerDrag(dx = 600f)
        assertThat(googleOpened).isEqualTo(0)
    }

    @Test
    fun screenshot_indicatorWithGoogle() {
        home(searchButton = true, widgetsPage = true, settingsButton = true, googleButton = true)
        compose.onRoot().captureRoboImage("src/test/screenshots/home_indicator_google.png")
    }

    @Test
    fun settingsButton_isOnlyThereWhenOn() {
        home(searchButton = true, widgetsPage = true, settingsButton = false)
        compose.onNodeWithContentDescription("Search apps").assertExists()
        compose.onNodeWithContentDescription("Settings").assertDoesNotExist()
    }

    /** Two fingers down together on the widgets page, moved [dy] together. */
    private fun twoFingerSwipeOnWidgets(dy: Float, secondFingerDelayMs: Long = 0) {
        compose.onNodeWithContentDescription("Widgets").performClick()
        compose.waitForIdle()
        compose.onRoot().performTouchInput {
            val start = center
            down(0, start)
            if (secondFingerDelayMs > 0) advanceEventTime(secondFingerDelayMs)
            down(1, start + Offset(120f, 0f))
            repeat(5) {
                updatePointerBy(0, Offset(0f, dy / 5))
                updatePointerBy(1, Offset(0f, dy / 5))
                move()
            }
            up(0)
            up(1)
        }
        compose.waitForIdle()
    }

    @Test
    fun widgetsPage_twoFingerSwipeUp_opensSearch() {
        home(widgetsPage = true, swipes = true)
        twoFingerSwipeOnWidgets(dy = -300f)
        assertThat(searchShown).isEqualTo("")
        assertThat(notificationsOpened).isEqualTo(0)
    }

    @Test
    fun widgetsPage_twoFingerSwipeDown_opensNotifications() {
        home(widgetsPage = true, swipes = true)
        twoFingerSwipeOnWidgets(dy = 300f)
        assertThat(notificationsOpened).isEqualTo(1)
        assertThat(searchShown).isNull()
    }

    @Test
    fun widgetsPage_aLateSecondFinger_isNoSwipe() {
        home(widgetsPage = true, swipes = true)
        twoFingerSwipeOnWidgets(dy = -300f, secondFingerDelayMs = 400)
        assertThat(searchShown).isNull()
    }

    @Test
    fun widgetsPage_withSwipesOff_twoFingersDoNothing() {
        home(widgetsPage = true, swipes = false)
        twoFingerSwipeOnWidgets(dy = 300f)
        assertThat(notificationsOpened).isEqualTo(0)
        assertThat(searchShown).isNull()
    }

    /** Two fingers down together on home's current page, moved [dx] sideways together, then lifted. */
    private fun twoFingerDrag(dx: Float) {
        compose.onRoot().performTouchInput {
            val start = center - Offset(60f, 0f)
            down(0, start)
            down(1, start + Offset(120f, 0f))
            repeat(10) {
                updatePointerBy(0, Offset(dx / 10, 0f))
                updatePointerBy(1, Offset(dx / 10, 0f))
                move()
            }
            up(0)
            up(1)
        }
        compose.waitForIdle()
    }

    @Test
    fun twoFingersSideways_dragFromTheLensToTheWidgetsPage_andBack() {
        home(widgetsPage = true)
        twoFingerDrag(dx = -600f)
        compose.onNodeWithContentDescription("Widgets").assertIsSelected()
        twoFingerDrag(dx = 600f)
        compose.onNodeWithContentDescription("Lens").assertIsSelected()
        assertThat(searchShown).isNull()
        assertThat(opened).isEmpty()
    }

    @Test
    fun twoFingersSideways_aShortSlowDrag_settlesBack() {
        home(widgetsPage = true)
        compose.onRoot().performTouchInput {
            val start = center
            down(0, start)
            down(1, start + Offset(120f, 0f))
            // Slowly, so it's no fling: a tenth of the page, over a second.
            repeat(10) {
                advanceEventTime(100)
                updatePointerBy(0, Offset(-8f, 0f))
                updatePointerBy(1, Offset(-8f, 0f))
                move()
            }
            up(0)
            up(1)
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Lens").assertIsSelected()
    }

    @Test
    fun twoFingersSideways_withSwipesOn_neverSwipe() {
        home(widgetsPage = true, swipes = true)
        twoFingerDrag(dx = -600f)
        compose.onNodeWithContentDescription("Widgets").assertIsSelected()
        assertThat(searchShown).isNull()
        assertThat(notificationsOpened).isEqualTo(0)
    }

    @Test
    fun longPressingAResult_opensItsMenu_andAnItemRuns() {
        home(open = "App 1", appMenu = true)
        compose.onAllNodesWithText("App 1").onLast().performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithText("App info").assertExists()
        compose.onNodeWithText("Hide from home").performClick()
        compose.waitForIdle()
        assertThat(hidden).containsExactly(items[1].key.id)
        assertThat(opened).isEmpty()
    }

    @Test
    fun aHiddenAppsMenu_offersToShowItOnHome() {
        home(open = "App 29", appMenu = true)
        compose.onAllNodesWithText("App 29").onLast().performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithText("Hide from home").assertDoesNotExist()
        compose.onNodeWithText("Show on home").performClick()
        compose.waitForIdle()
        assertThat(shown).containsExactly(items[29].key.id)
    }

    @Test
    fun withoutTheAppMenu_aLongPressOpensTheAppAsATapDoes() {
        home(open = "App 1", appMenu = false)
        compose.onAllNodesWithText("App 1").onLast().performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onNodeWithText("App info").assertDoesNotExist()
        assertThat(opened).containsExactly("App 1")
    }

    @Test
    fun withoutSearchOrPages_thereIsNoIndicator() {
        home(searchButton = false, widgetsPage = false)
        compose.onNodeWithContentDescription("Search apps").assertDoesNotExist()
        compose.onNodeWithContentDescription("Settings").assertDoesNotExist()
    }

    @Test
    fun typing_filters_andTappingAnAppOpensIt_andCloses() {
        home(open = "")
        compose.onNodeWithText("Search apps").performTextInput("App 2")
        compose.onNodeWithText("App 1").assertDoesNotExist()
        compose.onNodeWithText("App 25").performClick()
        compose.waitForIdle()
        assertThat(opened).containsExactly("App 25")
        assertThat(searchShown).isNull()
    }

    @Test
    fun searchAction_opensTheBestMatch() {
        home(open = "")
        compose.onNodeWithText("Search apps").performTextInput("app 7")
        compose.onNodeWithText("app 7").performImeAction()
        compose.waitForIdle()
        assertThat(opened).containsExactly("App 7")
    }

    @Test
    fun anAppThatDoesntOpen_leavesSearchOpen() {
        home(open = "", opens = false)
        compose.onNodeWithText("App 3").performClick()
        compose.waitForIdle()
        assertThat(opened).containsExactly("App 3")
        assertThat(searchShown).isEqualTo("")
    }

    @Test
    fun typedOnAKeyboard_searchStartsWithIt() {
        home(open = "App 1")
        compose.onAllNodesWithText("App 1").fetchSemanticsNodes().let { assertThat(it).isNotEmpty() }
        compose.onNodeWithText("App 2").assertDoesNotExist()
    }

    @Test
    fun noMatch_saysSo() {
        home(open = "zzz")
        compose.onNodeWithText("No apps found").assertExists()
    }

    @Test
    fun screenshot_search() {
        home(open = "App 1")
        compose.onRoot().captureRoboImage("src/test/screenshots/home_search.png")
    }

    @Test
    fun screenshot_indicatorWithSearch() {
        home(searchButton = true, widgetsPage = true, settingsButton = true)
        compose.onRoot().captureRoboImage("src/test/screenshots/home_indicator_search.png")
    }

    @Test
    fun screenshot_indicatorOnALightBackground_isDark() {
        home(
            searchButton = true,
            widgetsPage = true,
            settingsButton = true,
            background = Color(0xFFF3F1EC),
        )
        compose.onRoot().captureRoboImage("src/test/screenshots/home_indicator_light_background.png")
    }

    @Test
    fun screenshot_indicatorOnTheThemesOwnColor_invertsThePill() {
        home(
            searchButton = true,
            widgetsPage = true,
            settingsButton = true,
            background = Color(0xFF191C1E),
            settings = LauncherSettings(background = BackgroundMode.COLOR),
        )
        compose.onRoot().captureRoboImage("src/test/screenshots/home_indicator_theme_background.png")
    }

    /** The light theme on a dark wallpaper: the pill takes the light of the symbols beside it. */
    @Test
    fun screenshot_indicatorInTheLightThemeOnADarkBackground_matchesTheSymbols() {
        home(searchButton = true, widgetsPage = true, settingsButton = true, theme = ThemeMode.LIGHT)
        compose.onRoot().captureRoboImage("src/test/screenshots/home_indicator_light_theme_dark_background.png")
    }

    @Test
    fun screenshot_indicatorFadingBetweenPages() {
        home(searchButton = true, widgetsPage = true, settingsButton = true)
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Widgets").performClick()
        // Partway through the pill's fade from the lens tab to the widgets tab.
        compose.mainClock.advanceTimeBy(48)
        compose.onRoot().captureRoboImage("src/test/screenshots/home_indicator_fading.png")
    }
}

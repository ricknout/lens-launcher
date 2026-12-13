package nickrout.lenslauncher.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import nickrout.lenslauncher.data.settings.ThemeMode
import nickrout.lenslauncher.fakeApp
import nickrout.lenslauncher.lens.LensItem
import nickrout.lenslauncher.theme.LensTheme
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

    /** App 29 is hidden: it's not on the lens, but search finds it. */
    private val visible = items.dropLast(1)

    /** Home with search on, holding whether it's open as the activity does. */
    private fun home(
        searchButton: Boolean = true,
        widgetsPage: Boolean = false,
        open: String? = null,
        opens: Boolean = true,
    ) {
        compose.setContent {
            var search by remember { mutableStateOf(open) }
            searchShown = search
            LensTheme(ThemeMode.DARK, dynamicColor = false) {
                Box(Modifier.fillMaxSize().background(Color(0xFF263238))) {
                    HomeScreen(
                        state = HomeUiState(
                            loading = false,
                            items = visible,
                            searchItems = items,
                            widgetsPage = widgetsPage,
                            searchButton = searchButton,
                        ),
                        onLaunch = { _, _ -> },
                        search = search,
                        onSearchChange = { search = it },
                        onSearchOpen = { item -> opens.also { opened += item.label } },
                        onSettings = { settingsOpened++ },
                    )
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
    fun settingsButton_comesWithTheIndicator_andOpensSettings() {
        home(searchButton = false, widgetsPage = true)
        compose.onNodeWithContentDescription("Settings").performClick()
        assertThat(settingsOpened).isEqualTo(1)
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
        home(searchButton = true, widgetsPage = true)
        compose.onRoot().captureRoboImage("src/test/screenshots/home_indicator_search.png")
    }
}

package nickrout.lenslauncher.home

import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.IntSize
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.data.settings.ThemeMode
import nickrout.lenslauncher.fakeApp
import nickrout.lenslauncher.fakeIcon
import nickrout.lenslauncher.lens.LensItem
import nickrout.lenslauncher.theme.LensTheme
import nickrout.lenslauncher.widgets.WidgetChoice
import nickrout.lenslauncher.widgets.WidgetPickerList
import nickrout.lenslauncher.widgets.WidgetPreview
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class HomeScreenTest {

    @get:Rule val compose = createComposeRule()

    private val items = (0 until 30).map { i -> fakeApp(i).let { LensItem(it.key, it.label, it.icon) } }

    private fun home(widgetsPage: Boolean) {
        compose.setContent {
            LensTheme(ThemeMode.DARK, dynamicColor = false) {
                Box(Modifier.fillMaxSize().background(Color(0xFF263238))) {
                    HomeScreen(
                        state = HomeUiState(
                            loading = false,
                            items = items,
                            settings = LauncherSettings(widgetsPage = widgetsPage),
                            widgetsPage = widgetsPage,
                        ),
                        onLaunch = { _, _ -> },
                    )
                }
            }
        }
    }

    @Test
    fun withTheWidgetsPage_theIndicatorSwitchesToIt() {
        home(widgetsPage = true)
        compose.onNodeWithContentDescription("Lens").assertIsSelected()
        compose.onNodeWithContentDescription("Widgets").performClick()
        compose.onNodeWithContentDescription("Widgets").assertIsSelected()
        compose.onNodeWithText("Add widget").assertExists()
    }

    @Test
    fun withoutTheWidgetsPage_thereIsNoIndicator() {
        home(widgetsPage = false)
        compose.onNodeWithContentDescription("Widgets").assertDoesNotExist()
        compose.onNodeWithText("Add widget").assertDoesNotExist()
    }

    @Test
    fun screenshot_lensWithIndicator() {
        home(widgetsPage = true)
        compose.onRoot().captureRoboImage("src/test/screenshots/home_indicator.png")
    }

    private fun widgetChoice(app: String, label: String, description: String?, index: Int) = WidgetChoice(
        info = AppWidgetProviderInfo().apply { provider = ComponentName("com.example.$app", "W$index") },
        appLabel = app,
        label = label,
        description = description,
        preview = WidgetPreview.Image(fakeIcon(index, size = 192)),
        size = IntSize(400, 200),
        pageWidth = 800,
    )

    private fun picker() {
        compose.setContent {
            LensTheme(ThemeMode.LIGHT, dynamicColor = false) {
                Box(Modifier.background(Color(0xFFFCFCFF))) {
                    WidgetPickerList(
                        choices = listOf(
                            widgetChoice("Calendar", "Agenda", "Your upcoming events", 1),
                            widgetChoice("Calendar", "Month", null, 2),
                            widgetChoice("Clock", "Digital", "The time and your next alarm", 3),
                            widgetChoice("Weather", "Forecast", "Today and the week ahead", 4),
                        ),
                        onPick = {},
                    )
                }
            }
        }
    }

    @Test
    fun screenshot_widgetPicker() {
        picker()
        compose.onRoot().captureRoboImage("src/test/screenshots/widget_picker.png")
    }

    @Test
    fun widgetSearch_matchesNamesAppsAndDescriptions() {
        picker()
        compose.onNodeWithText("Search widgets").performTextInput("alarm")
        compose.onNodeWithText("Digital").assertExists()
        compose.onNodeWithText("Agenda").assertDoesNotExist()
        compose.onNodeWithText("Forecast").assertDoesNotExist()

        compose.onNodeWithText("alarm").performTextReplacement("calendar")
        compose.onNodeWithText("Agenda").assertExists()
        compose.onNodeWithText("Month").assertExists()
        compose.onNodeWithText("Digital").assertDoesNotExist()

        compose.onNodeWithText("calendar").performTextReplacement("nothing like it")
        compose.onNodeWithText("No widgets found").assertExists()
    }
}

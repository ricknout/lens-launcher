package nickrout.lenslauncher.store

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.PathParser
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.apps.IconRenderer
import nickrout.lenslauncher.data.apps.LauncherAppsSource
import nickrout.lenslauncher.data.launcher.AppShortcut
import nickrout.lenslauncher.data.settings.IconShape
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.data.settings.ThemeMode
import nickrout.lenslauncher.data.widgets.HomeWidget
import nickrout.lenslauncher.home.HomeIndicatorHeight
import nickrout.lenslauncher.home.HomeMenuActions
import nickrout.lenslauncher.home.HomePage
import nickrout.lenslauncher.home.HomeScreen
import nickrout.lenslauncher.home.HomeUiState
import nickrout.lenslauncher.home.HomeWidgetActions
import nickrout.lenslauncher.lens.LensEngine
import nickrout.lenslauncher.lens.LensInsets
import nickrout.lenslauncher.lens.LensItem
import nickrout.lenslauncher.lens.toLensStyle
import nickrout.lenslauncher.settings.AppearanceScreen
import nickrout.lenslauncher.settings.LensSettingsScreen
import nickrout.lenslauncher.settings.SettingsHomeScreen
import nickrout.lenslauncher.theme.LensTheme
import nickrout.lenslauncher.widgets.widgetCornerRadius
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Google Play screenshots, also shown in the README. Each subclass renders the same eight screens at one Play
 * device size into the folder Gradle Play Publisher uploads from, so `recordRoborazziDebug` regenerates them, CI's
 * `verifyRoborazziDebug` fails a change that alters them without re-recording, and `publishReleaseListing`
 * (run by promote.yml on each release) uploads whichever sets changed.
 *
 * They show the real screens in the fallback palette (Android's default blue), with generic apps on a wallpaper-like
 * gradient, so they're the same on every machine and show no other company's icons.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class StoreScreenshots(
    private val folder: String,
    private val homeIconSizeDp: Float,
    /** The widgets page's columns at this size ([WidgetLayout.columnsFor]). */
    private val widgetColumns: Int,
) {

    @get:Rule val compose = createComposeRule()

    private fun capture(name: String) =
        compose.onRoot().captureRoboImage("src/main/play/listings/en-US/graphics/$folder/$name.png")

    private val homeSettings get() = LauncherSettings(iconSizeDp = homeIconSizeDp, showNewAppTag = false)

    private fun themed(content: @Composable () -> Unit) = compose.setContent {
        LensTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false, content = content)
    }

    /** Home as a free user has it, or with Pro's [widgets page][pro], bottom menu and app menu. */
    private fun home(pro: Boolean = false, page: HomePage = HomePage.LENS, search: String? = null) =
        compose.setContent {
            LensTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                Box(Modifier.fillMaxSize().background(Wallpaper)) {
                    HomeScreen(
                        state = HomeUiState(
                            loading = false,
                            items = StoreApps.items,
                            settings = homeSettings,
                            appMenu = pro,
                            widgetsPage = pro,
                            widgets = if (pro) StoreWidgets.layout(widgetColumns) else emptyList(),
                            searchButton = pro,
                            settingsButton = pro,
                        ),
                        onLaunch = { _, _ -> },
                        modifier = Modifier.testTag("home"),
                        menu = HomeMenuActions(loadShortcuts = { key -> StoreApps.shortcuts(key) }),
                        widgetActions = HomeWidgetActions(content = { widget, _ -> StoreWidgets.Content(widget.id) }),
                        initialPage = page,
                        search = search,
                    )
                }
            }
        }

    /**
     * Touches down near app [label] on the home grid and rests on it for [restMs], the lens risen beneath. [withMenu]
     * says home has its bottom menu, which raises the grid's bottom edge.
     */
    private fun restOn(label: String, restMs: Long, withMenu: Boolean = false) {
        val root = compose.onRoot().fetchSemanticsNode().size
        val target = restingCenter(StoreApps.items.indexOfFirst { it.label == label }, root, withMenu)
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("home").performTouchInput {
            down(target - Offset(60f, 60f))
            moveTo(target - Offset(20f, 20f))
            moveTo(target)
        }
        compose.mainClock.advanceTimeBy(restMs)
    }

    @Test
    fun home_1() {
        home()
        capture("1-home")
    }

    @Test
    fun homeLens_2() {
        home()
        restOn(LENS_TARGET, restMs = 1_500) // long enough for the lens's bounce to settle
        capture("2-home_lens")
    }

    @Test
    fun settings_3() {
        themed { SettingsHomeScreen(isDefaultHome = true, onSetDefaultHome = {}, onShowApps = {}, onNavigate = {}) }
        capture("3-settings")
    }

    @Test
    fun settingsLens_4() {
        themed { LensSettingsScreen(LauncherSettings(), onUpdate = {}, onReset = {}, onBack = {}) }
        capture("4-settings_lens")
    }

    @Test
    fun settingsAppearance_5() {
        themed { AppearanceScreen(LauncherSettings(), iconPacks = emptyList(), {}, {}, {}) }
        capture("5-settings_appearance")
    }

    @Test
    fun homeWidgets_6() {
        home(pro = true, page = HomePage.WIDGETS)
        capture("6-home_widgets")
    }

    @Test
    fun homeAppMenu_7() {
        home(pro = true)
        // Past the hold delay, and long enough for the lens and then the menu to settle.
        restOn(MENU_TARGET, restMs = 2_000, withMenu = true)
        capture("7-home_app_menu")
    }

    @Test
    fun homeSearch_8() {
        home(pro = true, search = SEARCH_QUERY)
        capture("8-home_search")
    }

    /** Where [index] sits on the grid before the lens rises, from the engine the home grid draws with. */
    private fun restingCenter(index: Int, size: IntSize, withMenu: Boolean): Offset {
        val density = compose.density.density
        // Colors don't move icons, so any scheme gives the same layout.
        val style = homeSettings.toLensStyle(darkColorScheme())
        val engine = LensEngine()
        val bottom = if (withMenu) HomeIndicatorHeight.value * density else 0f
        engine.compute(
            StoreApps.items.size,
            size,
            LensInsets(bottom = bottom),
            homeIconSizeDp * density,
            null,
            0f,
            style,
        )
        return engine.rect(index).center
    }

    private companion object {
        const val LENS_TARGET = "Maps"
        const val MENU_TARGET = "Recipes"
        const val SEARCH_QUERY = "Ca"

        /** Stands in for a wallpaper: Lens Launcher's dark palette's background, lit with its blue from above. */
        val Wallpaper = Brush.verticalGradient(
            0f to Color(0xFF0E4560),
            0.45f to Color(0xFF172328),
            1f to Color(0xFF0B0E10),
        )
    }
}

@Config(qualifiers = "w360dp-h720dp-xxhdpi")
class PhoneStoreScreenshotsTest : StoreScreenshots("phone-screenshots", homeIconSizeDp = 32f, widgetColumns = 4)

@Config(qualifiers = "w600dp-h960dp-xhdpi")
class SevenInchTabletStoreScreenshotsTest :
    StoreScreenshots("tablet-screenshots", homeIconSizeDp = 32f, widgetColumns = 6)

@Config(qualifiers = "w800dp-h1280dp-xhdpi")
class TenInchTabletStoreScreenshotsTest :
    StoreScreenshots("large-tablet-screenshots", homeIconSizeDp = 40f, widgetColumns = 8)

/**
 * Thirty generic apps: a Material Symbol on an adaptive icon in tones of the fallback palette (Android's default blue),
 * so they sit with the screens around them rather than clash, rendered as the app renders icons.
 */
private object StoreApps {

    /** Background and glyph: a pale glyph on the deeper blues, a deep one on the lighter blues. */
    private val tones = listOf(
        0xFF00668B to 0xFFC1E8FF,
        0xFF4BB6E8 to 0xFF001E2C,
        0xFF004C69 to 0xFFC1E8FF,
        0xFFC1E8FF to 0xFF00668B,
        0xFF0081B0 to 0xFFFFFFFF,
        0xFF7DD0FF to 0xFF001E2C,
    ).map { (background, glyph) -> background.toInt() to glyph.toInt() }

    val items: List<LensItem> = StoreGlyphs
        .mapIndexed { i, (label, path) ->
            val (background, glyph) = tones[i % tones.size]
            LensItem(AppKey("store.app$i", "store.app$i.Main", 0), label, icon(path, background, glyph))
        }
        .sortedBy { it.label }

    /** Two generic shortcuts for the app [key], with its icon, as a recipe app might offer. */
    fun shortcuts(key: AppKey): List<AppShortcut> {
        val icon = items.first { it.key == key }.icon
        return listOf("Search recipes", "Shopping list").mapIndexed { i, label ->
            AppShortcut(key, "shortcut$i", label, icon)
        }
    }

    private fun icon(pathData: String, color: Int, glyphColor: Int): Bitmap {
        // The glyph covers the middle third of the 108-unit adaptive canvas, as typical app icons do.
        val foreground = createBitmap(ADAPTIVE_PX, ADAPTIVE_PX)
        val glyph = PathParser.createPathFromPathData(pathData)
        val scale = ADAPTIVE_PX / 3f / GLYPH_VIEWPORT
        glyph.transform(
            Matrix().apply { setScale(scale, scale) }.apply {
                postTranslate(
                    ADAPTIVE_PX / 3f,
                    ADAPTIVE_PX / 3f,
                )
            },
        )
        Canvas(foreground).drawPath(
            glyph,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = glyphColor
            },
        )
        val resources = ApplicationProvider.getApplicationContext<Context>().resources
        val drawable = AdaptiveIconDrawable(ColorDrawable(color), BitmapDrawable(resources, foreground))
        return IconRenderer.renderShaped(drawable, LauncherAppsSource.MAX_ICON_PX, IconShape.CIRCLE, shadow = true)
    }

    private const val ADAPTIVE_PX = 432
    private const val GLYPH_VIEWPORT = 960f
}

/** Generic widgets for the widgets page: a clock, the weather, an agenda and a note, drawn as their apps might. */
private object StoreWidgets {

    private val Dark = Color(0xFF001E2C)
    private val Light = Color(0xFFE1F2FB)
    private val Muted = Color(0xFF9FC6D9)

    /** A full-width clock, then weather and agenda side by side, then a full-width note, in a grid of [columns]. */
    fun layout(columns: Int): List<HomeWidget> = listOf(
        columns to 2,
        columns / 2 to 2,
        columns - columns / 2 to 2,
        columns to 2,
    ).mapIndexed { i, (cols, rows) ->
        HomeWidget(i + 1, cols, rows, ComponentName("store.widget$i", "store.widget$i.Widget"), 0L)
    }

    @Composable
    fun Content(id: Int) {
        when (id) {
            1 -> Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.Center) {
                Text("10:08", color = Color.White, style = MaterialTheme.typography.displayLarge.big())
                Text("Sunday, December 13", color = Light, style = MaterialTheme.typography.bodyLarge)
            }

            2 -> Card(Color(0xFFC2E8FF)) {
                Text("Cloudy", color = Dark, style = MaterialTheme.typography.bodyLarge)
                Text("18°", color = Dark, style = MaterialTheme.typography.displayLarge)
                Text("H 21°  L 12°", color = Dark.copy(alpha = 0.7f), style = MaterialTheme.typography.bodyLarge)
            }

            3 -> Card(Color(0xFF26343B)) {
                Text("Today", color = Muted, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                Event("9:30", "Gym")
                Spacer(Modifier.height(8.dp))
                Event("12:30", "Lunch")
            }

            else -> Card(Color(0xFFE8EEF1)) {
                Text("Groceries", color = Dark, style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Coffee · Lemons · Bread · Basil",
                    color = Dark.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }

    @Composable
    private fun Card(color: Color, content: @Composable () -> Unit) {
        Column(
            Modifier
                .fillMaxSize()
                .background(color, RoundedCornerShape(widgetCornerRadius()))
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
        ) { content() }
    }

    @Composable
    private fun Event(time: String, title: String) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(time, color = Muted, style = MaterialTheme.typography.bodyLarge)
            Text(title, color = Light, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
        }
    }

    private fun TextStyle.big() = copy(fontSize = 72.sp, lineHeight = 80.sp)
}

package nickrout.lenslauncher.store

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.PathParser
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.apps.IconRenderer
import nickrout.lenslauncher.data.apps.LauncherAppsSource
import nickrout.lenslauncher.data.settings.IconShape
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.data.settings.ThemeMode
import nickrout.lenslauncher.home.HomeScreen
import nickrout.lenslauncher.home.HomeUiState
import nickrout.lenslauncher.lens.LensEngine
import nickrout.lenslauncher.lens.LensInsets
import nickrout.lenslauncher.lens.LensItem
import nickrout.lenslauncher.lens.toLensStyle
import nickrout.lenslauncher.settings.AppearanceScreen
import nickrout.lenslauncher.settings.LensSettingsScreen
import nickrout.lenslauncher.settings.SettingsHomeScreen
import nickrout.lenslauncher.theme.LensTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Google Play screenshots, also shown in the README. Each subclass renders the same five screens at one Play
 * device size into the folder Gradle Play Publisher uploads from, so `recordRoborazziDebug` regenerates them, CI's
 * `verifyRoborazziDebug` fails a change that alters them without re-recording, and `publishReleaseListing`
 * (run by promote.yml on each release) uploads whichever sets changed.
 *
 * They show the real screens in the fallback palette (Android's default blue), with generic apps on a wallpaper-like
 * gradient, so they're the same on every machine and show no other company's icons.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class StoreScreenshots(private val folder: String, private val homeIconSizeDp: Float) {

    @get:Rule val compose = createComposeRule()

    private fun capture(name: String) =
        compose.onRoot().captureRoboImage("src/main/play/listings/en-US/graphics/$folder/$name.png")

    private val homeSettings get() = LauncherSettings(iconSizeDp = homeIconSizeDp, showNewAppTag = false)

    private fun themed(content: @Composable () -> Unit) = compose.setContent {
        LensTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false, content = content)
    }

    private fun home() = compose.setContent {
        LensTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
            Box(Modifier.fillMaxSize().background(Wallpaper)) {
                HomeScreen(
                    state = HomeUiState(loading = false, items = StoreApps.items, settings = homeSettings),
                    onLaunch = { _, _ -> },
                    modifier = Modifier.testTag("home"),
                )
            }
        }
    }

    @Test
    fun home_1() {
        home()
        capture("1-home")
    }

    @Test
    fun homeLens_2() {
        home()
        val root = compose.onRoot().fetchSemanticsNode().size
        val target = restingCenter(StoreApps.items.indexOfFirst { it.label == LENS_TARGET }, root)
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("home").performTouchInput {
            down(target - Offset(60f, 60f))
            moveTo(target - Offset(20f, 20f))
            moveTo(target)
        }
        compose.mainClock.advanceTimeBy(1_500) // long enough for the lens's bounce to settle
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

    /** Where [index] sits on the grid before the lens rises, from the engine the home grid draws with. */
    private fun restingCenter(index: Int, size: IntSize): Offset {
        val density = compose.density.density
        // Colors don't move icons, so any scheme gives the same layout.
        val style = homeSettings.toLensStyle(darkColorScheme())
        val engine = LensEngine()
        engine.compute(StoreApps.items.size, size, LensInsets(), homeIconSizeDp * density, null, 0f, style)
        return engine.rect(index).center
    }

    private companion object {
        const val LENS_TARGET = "Maps"

        /** Stands in for a wallpaper: Lens Launcher's dark palette's background, lit with its blue from above. */
        val Wallpaper = Brush.verticalGradient(
            0f to Color(0xFF0E4560),
            0.45f to Color(0xFF172328),
            1f to Color(0xFF0B0E10),
        )
    }
}

@Config(qualifiers = "w360dp-h720dp-xxhdpi")
class PhoneStoreScreenshotsTest : StoreScreenshots("phone-screenshots", homeIconSizeDp = 32f)

@Config(qualifiers = "w600dp-h960dp-xhdpi")
class SevenInchTabletStoreScreenshotsTest : StoreScreenshots("tablet-screenshots", homeIconSizeDp = 32f)

@Config(qualifiers = "w800dp-h1280dp-xhdpi")
class TenInchTabletStoreScreenshotsTest : StoreScreenshots("large-tablet-screenshots", homeIconSizeDp = 40f)

/** Thirty generic apps: a white Material Symbol on a colored adaptive icon, rendered as the app renders icons. */
private object StoreApps {

    private val colors = listOf(
        0xFFE53935, 0xFF8E24AA, 0xFF3949AB, 0xFF039BE5, 0xFF00897B, 0xFF7CB342,
        0xFFFDD835, 0xFFFB8C00, 0xFF6D4C41, 0xFFD81B60, 0xFF5E35B1, 0xFF00ACC1,
    ).map { it.toInt() }

    val items: List<LensItem> = StoreGlyphs
        .mapIndexed { i, (label, path) ->
            LensItem(AppKey("store.app$i", "store.app$i.Main", 0), label, icon(path, colors[i % colors.size]))
        }
        .sortedBy { it.label }

    private fun icon(pathData: String, color: Int): Bitmap {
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
                this.color =
                    android.graphics.Color.WHITE
            },
        )
        val resources = ApplicationProvider.getApplicationContext<Context>().resources
        val drawable = AdaptiveIconDrawable(ColorDrawable(color), BitmapDrawable(resources, foreground))
        return IconRenderer.renderShaped(drawable, LauncherAppsSource.MAX_ICON_PX, IconShape.CIRCLE, shadow = true)
    }

    private const val ADAPTIVE_PX = 432
    private const val GLYPH_VIEWPORT = 960f
}

package nickrout.lenslauncher.theme

import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import nickrout.lenslauncher.data.settings.ThemeMode

/**
 * The only three colors the app uses: [background], [primary] for text and icons that lead (very high contrast
 * against the background), and [secondary] for text and icons that support (less contrast, still very readable).
 * Solid fills use [primary] or [secondary] with [background] as the content color on top.
 */
@Immutable
data class LensPalette(val background: Color, val primary: Color, val secondary: Color)

/**
 * Taken from the system palette on Android 12+, subtly: a near-white or near-black neutral background, the
 * accent's darkest (or lightest) tone for primary, and a mid accent tone for secondary.
 */
@RequiresApi(Build.VERSION_CODES.S)
private fun systemPalette(context: Context, dark: Boolean): LensPalette {
    fun color(id: Int) = Color(context.getColor(id))
    return if (dark) {
        LensPalette(
            background = color(android.R.color.system_neutral1_900),
            primary = color(android.R.color.system_accent1_100),
            secondary = color(android.R.color.system_accent1_300),
        )
    } else {
        LensPalette(
            background = color(android.R.color.system_neutral1_10),
            primary = color(android.R.color.system_accent1_900),
            secondary = color(android.R.color.system_accent1_600),
        )
    }
}

/**
 * The same tones of Android's default blue (the system palette with no wallpaper colors), for Android 11 and below.
 */
private val LightPalette = LensPalette(Color(0xFFFCFCFF), Color(0xFF001E2C), Color(0xFF00668B))
private val DarkPalette = LensPalette(Color(0xFF191C1E), Color(0xFFC1E8FF), Color(0xFF4BB6E8))

@Composable
fun isDarkTheme(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun lensPalette(themeMode: ThemeMode, dynamicColor: Boolean): LensPalette =
    lensPalette(isDarkTheme(themeMode), dynamicColor)

/** The [dark] or light palette: the system's on Android 12+ with [dynamicColor], else the fallback. */
@Composable
fun lensPalette(dark: Boolean, dynamicColor: Boolean = true): LensPalette {
    val context = LocalContext.current
    return when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> systemPalette(context, dark)
        dark -> DarkPalette
        else -> LightPalette
    }
}

/**
 * Every Material role mapped onto the three [LensPalette] colors, so stock components (switches, sliders,
 * dialogs, menus, snackbars) stay within them: surfaces and containers are the background, "on" colors and
 * outlines are primary or secondary, and filled containers carry the background as their content color.
 */
fun LensPalette.toColorScheme(dark: Boolean): ColorScheme {
    val b = background
    val p = primary
    val s = secondary
    val scheme = if (dark) darkColorScheme() else lightColorScheme()
    return scheme.copy(
        primary = p, onPrimary = b, primaryContainer = p, onPrimaryContainer = b, inversePrimary = b,
        secondary = s, onSecondary = b, secondaryContainer = s, onSecondaryContainer = b,
        tertiary = p, onTertiary = b, tertiaryContainer = s, onTertiaryContainer = b,
        background = b, onBackground = p, surface = b, onSurface = p,
        surfaceVariant = b, onSurfaceVariant = s, surfaceTint = b,
        inverseSurface = p, inverseOnSurface = b,
        error = p, onError = b, errorContainer = p, onErrorContainer = b,
        outline = s, outlineVariant = s, scrim = Color.Black,
        surfaceBright = b, surfaceDim = b, surfaceContainerLowest = b, surfaceContainerLow = b,
        surfaceContainer = b, surfaceContainerHigh = b, surfaceContainerHighest = b,
    )
}

/**
 * Like the system Settings app, colors always follow the system palette (wallpaper or chosen color style) on
 * Android 12+, falling back to Android's default blue below that. [dynamicColor] exists only for deterministic tests.
 */
@Composable
fun LensTheme(themeMode: ThemeMode = ThemeMode.SYSTEM, dynamicColor: Boolean = true, content: @Composable () -> Unit) {
    LensTheme(isDarkTheme(themeMode), dynamicColor, content)
}

/**
 * The opposite of the surrounding [LensTheme]: dark in a light theme and light in a dark one, from the same system
 * palette. Pro uses it so its screen and sheet stand apart from the rest of settings.
 */
@Composable
fun InverseLensTheme(content: @Composable () -> Unit) {
    val theme = LocalLensTheme.current
    LensTheme(!theme.dark, theme.dynamicColor, content)
}

/** The palette of [InverseLensTheme], for a piece of the opposite theme within this one. */
@Composable
fun inverseLensPalette(): LensPalette {
    val theme = LocalLensTheme.current
    return lensPalette(!theme.dark, theme.dynamicColor)
}

/** Whether a color scheme is dark, so [InverseLensTheme] can pick the other one. */
@Immutable
private data class LensThemeInfo(val dark: Boolean, val dynamicColor: Boolean)

private val LocalLensTheme = staticCompositionLocalOf { LensThemeInfo(dark = false, dynamicColor = true) }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LensTheme(dark: Boolean, dynamicColor: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLensTheme provides LensThemeInfo(dark, dynamicColor)) {
        MaterialExpressiveTheme(
            colorScheme = lensPalette(dark, dynamicColor).toColorScheme(dark),
            motionScheme = MotionScheme.expressive(),
            typography = LensTypography,
            content = content,
        )
    }
}

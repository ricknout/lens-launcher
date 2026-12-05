package nickrout.lenslauncher.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import nickrout.lenslauncher.data.settings.ThemeMode

/** Lens Launcher's pink accent, carried over from 3.x. */
val LensPink = Color(0xFFF50057)

private val LightColors = lightColorScheme(
    primary = Color(0xFFB80049),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD9DE),
    onPrimaryContainer = Color(0xFF400014),
    secondary = Color(0xFF75565B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFD9DE),
    onSecondaryContainer = Color(0xFF2C1519),
    tertiary = Color(0xFF7A5733),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDCBE),
    onTertiaryContainer = Color(0xFF2C1600),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFB2BE),
    onPrimary = Color(0xFF660025),
    primaryContainer = Color(0xFF8F0037),
    onPrimaryContainer = Color(0xFFFFD9DE),
    secondary = Color(0xFFE5BDC2),
    onSecondary = Color(0xFF43292D),
    secondaryContainer = Color(0xFF5C3F43),
    onSecondaryContainer = Color(0xFFFFD9DE),
    tertiary = Color(0xFFECBE91),
    onTertiary = Color(0xFF462A09),
    tertiaryContainer = Color(0xFF5F401E),
    onTertiaryContainer = Color(0xFFFFDCBE),
)

@Composable
fun isDarkTheme(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun lensColorScheme(themeMode: ThemeMode, dynamicColor: Boolean): ColorScheme {
    val dark = isDarkTheme(themeMode)
    val context = LocalContext.current
    return when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)

        dark -> DarkColors

        else -> LightColors
    }
}

/**
 * Like the system Settings app, colours always follow the system palette (wallpaper or chosen colour style) on
 * Android 12+, falling back to the Lens pink scheme below that. [dynamicColor] exists only for deterministic tests.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LensTheme(themeMode: ThemeMode = ThemeMode.SYSTEM, dynamicColor: Boolean = true, content: @Composable () -> Unit) {
    MaterialExpressiveTheme(
        colorScheme = lensColorScheme(themeMode, dynamicColor),
        motionScheme = MotionScheme.expressive(),
        typography = LensTypography,
        content = content,
    )
}

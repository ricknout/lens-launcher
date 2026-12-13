package nickrout.lenslauncher.home

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import nickrout.lenslauncher.theme.lensPalette
import nickrout.lenslauncher.widgets.WallpaperContent

/**
 * The [WallpaperContent] that reads on home's [background]: dark on a light color, light on a dark one. With no
 * color (null), home shows the wallpaper, and this follows Android's hint that it suits dark text, as Pixel Launcher
 * does, changing with the wallpaper.
 */
@Composable
fun rememberWallpaperContent(background: Color?): WallpaperContent {
    val context = LocalContext.current
    var wallpaperIsLight by remember { mutableStateOf(wallpaperIsLight(context)) }
    DisposableEffect(context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return@DisposableEffect onDispose {}
        val manager = WallpaperManager.getInstance(context)
        val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
            if (which and WallpaperManager.FLAG_SYSTEM != 0) wallpaperIsLight = colors.isLight()
        }
        manager.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
        // The wallpaper may have changed while home was away.
        wallpaperIsLight = wallpaperIsLight(context)
        onDispose { manager.removeOnColorsChangedListener(listener) }
    }
    val light = if (background != null) background.luminance() > LIGHT_LUMINANCE else wallpaperIsLight
    // The settings palette in the theme that reads on it: near-black from the light theme, near-white from the dark.
    return if (light) {
        WallpaperContent.dark(
            lensPalette(dark = false),
        )
    } else {
        WallpaperContent.light(lensPalette(dark = true))
    }
}

private fun wallpaperIsLight(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return false
    return runCatching {
        WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM).isLight()
    }.getOrDefault(false)
}

/** Whether these colors suit dark text: Android's own hint from 12, and the main color's lightness before it. */
private fun WallpaperColors?.isLight(): Boolean = when {
    this == null -> false
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 -> Color(primaryColor.toArgb()).luminance() > LIGHT_LUMINANCE
    else -> false
}

/** Above this luminance a background is light, and takes dark content. */
private const val LIGHT_LUMINANCE = 0.5f

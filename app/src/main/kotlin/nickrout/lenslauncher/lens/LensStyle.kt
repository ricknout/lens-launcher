package nickrout.lenslauncher.lens

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import nickrout.lenslauncher.data.settings.BackgroundMode
import nickrout.lenslauncher.data.settings.IconShape
import nickrout.lenslauncher.data.settings.LauncherSettings

/** Everything the lens needs to draw, resolved from [LauncherSettings] and the current theme. */
@Immutable
data class LensStyle(
    val iconSize: Dp = LauncherSettings.DEFAULT_ICON_SIZE_DP.dp,
    val distortionFactor: Float = LauncherSettings.DEFAULT_DISTORTION_FACTOR,
    val scaleFactor: Float = LauncherSettings.DEFAULT_SCALE_FACTOR,
    val animationDurationMs: Int = LauncherSettings.DEFAULT_ANIMATION_DURATION_MS,
    val showNameOnHover: Boolean = true,
    val showNewAppTag: Boolean = true,
    val showTouchSelection: Boolean = false,
    val hapticOnHover: Boolean = false,
    val hapticOnLaunch: Boolean = true,
    val highlightColor: Color = Color(0xFFF50057),
    /** Solid background, or null to show the wallpaper. */
    val backgroundColor: Color? = null,
    /** Over the wallpaper, a soft shade at the top and bottom. */
    val wallpaperScrim: Boolean = true,
    val iconShape: IconShape = IconShape.CIRCLE,
    /** A group's icon and its open panel are filled with this, as Pixel Launcher's folders are. */
    val groupColor: Color = Color.White,
    /** The open panel's title, back symbol and app names. */
    val groupContentColor: Color = Color.Black,
)

/**
 * [themeHighlight] is the highlight when it's set to match the theme. Home passes the color it draws on its background
 * in, as the widget border is, so the highlight reads on the wallpaper. For the same reason it passes that color as
 * [groupColor], so a group stands out from what's behind it, and the other theme color as [groupContentColor].
 */
fun LauncherSettings.toLensStyle(
    colors: ColorScheme,
    themeHighlight: Color = colors.primary,
    groupColor: Color = colors.primary,
    groupContentColor: Color = colors.background,
): LensStyle = LensStyle(
    iconSize = iconSizeDp.dp,
    distortionFactor = distortionFactor,
    scaleFactor = scaleFactor,
    animationDurationMs = animationDurationMs,
    showNameOnHover = showNameOnHover,
    showNewAppTag = showNewAppTag,
    showTouchSelection = showTouchSelection,
    hapticOnHover = hapticOnHover,
    hapticOnLaunch = hapticOnLaunch,
    highlightColor = highlightColor?.let(::Color) ?: themeHighlight,
    backgroundColor = when (background) {
        BackgroundMode.WALLPAPER -> null
        BackgroundMode.COLOR -> backgroundColor?.let(::Color) ?: colors.background
    },
    wallpaperScrim = wallpaperScrim,
    iconShape = iconShape,
    groupColor = groupColor,
    groupContentColor = groupContentColor,
)

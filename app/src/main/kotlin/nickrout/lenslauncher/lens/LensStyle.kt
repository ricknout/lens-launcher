package nickrout.lenslauncher.lens

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import nickrout.lenslauncher.data.settings.BackgroundMode
import nickrout.lenslauncher.data.settings.IconShape
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.data.settings.LensNames

/** What an app with notifications shows: nothing, a dot as Pixel Launcher draws it, or how many it has (Pro). */
enum class NotificationIndicator { NONE, DOTS, NUMBERS }

/** Everything the lens needs to draw, resolved from [LauncherSettings] and the current theme. */
@Immutable
data class LensStyle(
    val iconSize: Dp = LauncherSettings.DEFAULT_ICON_SIZE_DP.dp,
    val distortionFactor: Float = LauncherSettings.DEFAULT_DISTORTION_FACTOR,
    val scaleFactor: Float = LauncherSettings.DEFAULT_SCALE_FACTOR,
    val animationDurationMs: Int = LauncherSettings.DEFAULT_ANIMATION_DURATION_MS,
    /** How the lens moves icons. */
    val lensType: LensType = LensType.FULL_SCREEN,
    /** How far a [LensType.BUBBLE] lens reaches from the finger, and how many times apart it spreads its middle. */
    val bubbleRadius: Dp = LauncherSettings.DEFAULT_BUBBLE_RADIUS_DP.dp,
    val bubbleMagnification: Float = LauncherSettings.DEFAULT_BUBBLE_MAGNIFICATION,
    val showNameOnHover: Boolean = true,
    /** Which items always show their names beneath them. */
    val lensNames: LensNames = LensNames.NONE,
    val showNewAppTag: Boolean = true,
    /** What shows on apps with notifications. */
    val notificationIndicator: NotificationIndicator = NotificationIndicator.NONE,
    /** A notification count's number, drawn on [highlightColor]. */
    val notificationTextColor: Color = Color.White,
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
 * in, as the widget border is, so the highlight reads on the wallpaper. Groups are Lens Launcher's own background
 * ([groupColor]) with its primary on them ([groupContentColor]), so they're dark in the dark theme and light in the
 * light one, whatever the wallpaper.
 */
fun LauncherSettings.toLensStyle(
    colors: ColorScheme,
    themeHighlight: Color = colors.primary,
    groupColor: Color = colors.background,
    groupContentColor: Color = colors.primary,
): LensStyle = LensStyle(
    iconSize = iconSizeDp.dp,
    distortionFactor = distortionFactor,
    bubbleRadius = bubbleRadiusDp.dp,
    bubbleMagnification = bubbleMagnification,
    scaleFactor = scaleFactor,
    animationDurationMs = animationDurationMs,
    showNameOnHover = showNameOnHover,
    lensNames = lensNames,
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

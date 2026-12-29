package nickrout.lenslauncher.data.settings

import androidx.annotation.ColorInt
import nickrout.lenslauncher.lens.LensType

enum class BackgroundMode { WALLPAPER, COLOR }

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class SortType {
    LABEL_ASCENDING,
    LABEL_DESCENDING,
    INSTALL_DATE_NEWEST_FIRST,
    INSTALL_DATE_OLDEST_FIRST,
    ICON_HUE_ASCENDING,
    ICON_HUE_DESCENDING,
    OPEN_COUNT_MOST_FIRST,
    OPEN_COUNT_LEAST_FIRST,

    /** The user's own order, dragged into place on the Apps screen. A Pro feature. */
    CUSTOM,
}

/** Which items on the lens always show their names beneath them, not only while the finger is on them. */
enum class LensNames { NONE, GROUPS, ALL }

/** How home gathers apps into groups on the lens, each opening a lens of its own. */
enum class GroupingType {
    /** Every app on the one lens. */
    NONE,

    /** By the first letter of each app's name. */
    FIRST_LETTER,

    /** By the category each app declares to Android (games, social, maps...). A Pro feature. */
    CATEGORY,

    /** Work apps together, personal apps loose. A Pro feature. */
    WORK_PROFILE,

    /** The user's own folders, with apps not in one loose beside them. A Pro feature. */
    FOLDERS,
    ;

    /** Whether this grouping needs Pro. */
    val isPro: Boolean get() = this == CATEGORY || this == WORK_PROFILE || this == FOLDERS
}

/**
 * Every user-facing setting. Colors set to null follow the current Material theme
 * (dynamic color where available).
 */
data class LauncherSettings(
    val iconSizeDp: Float = DEFAULT_ICON_SIZE_DP,
    val distortionFactor: Float = DEFAULT_DISTORTION_FACTOR,
    val scaleFactor: Float = DEFAULT_SCALE_FACTOR,
    val animationDurationMs: Int = DEFAULT_ANIMATION_DURATION_MS,
    /** How the lens moves icons: across the whole screen, or as a bubble around the finger (Pro). */
    val lensType: LensType = LensType.FULL_SCREEN,
    /** How far the bubble lens reaches from the finger. */
    val bubbleRadiusDp: Float = DEFAULT_BUBBLE_RADIUS_DP,
    /** How many times apart the bubble lens spreads the apps under the finger. */
    val bubbleMagnification: Float = DEFAULT_BUBBLE_MAGNIFICATION,
    val hapticOnHover: Boolean = false,
    val hapticOnLaunch: Boolean = true,
    val showNameOnHover: Boolean = true,
    val lensNames: LensNames = LensNames.NONE,
    val showNewAppTag: Boolean = true,
    /** A dot on apps with notifications, once Lens Launcher has notification access. */
    val notificationDots: Boolean = false,
    /** The dots show how many notifications each app has. A Pro feature. */
    val notificationCounts: Boolean = false,
    val showTouchSelection: Boolean = false,
    val background: BackgroundMode = BackgroundMode.WALLPAPER,
    @param:ColorInt val backgroundColor: Int? = null,
    @param:ColorInt val highlightColor: Int? = null,
    val iconShape: IconShape = IconShape.CIRCLE,
    /** The icon pack's package name, or null for the system icons. */
    val iconPack: String? = null,
    /** Apps' own icons drawn as a symbol on a tinted shape, as Pixel Launcher's themed icons are. */
    val monochromeIcons: Boolean = false,
    val sortType: SortType = SortType.LABEL_ASCENDING,
    /** How apps are gathered into groups on the lens. */
    val grouping: GroupingType = GroupingType.NONE,
    /** A group only one app would be in (the one app starting with a letter, say) is a group still, not that app. */
    val groupSingleApps: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Holding on an app in the raised lens opens its app menu. A Pro feature. */
    val lensAppMenu: Boolean = true,
    /** How long a finger rests on an app in the lens before its menu opens, or on a group before it opens. */
    val holdDelayMs: Int = DEFAULT_HOLD_DELAY_MS,
    /** A soft shade at the top and bottom of the wallpaper, behind the status bar and home's buttons. */
    val wallpaperScrim: Boolean = true,
    /** A second home page for widgets, chosen from an indicator below the lens. A Pro feature. */
    val widgetsPage: Boolean = false,
    /** A search button below the lens, and typing on a keyboard, open search. A Pro feature. */
    val searchButton: Boolean = false,
    /** A settings button below the lens opens Settings. A Pro feature. */
    val settingsButton: Boolean = false,
    /** A Google button below the lens, before the pages, opens the Google app. A Pro feature. */
    val googleButton: Boolean = false,
    /** Swiping up with two fingers on home opens search. A Pro feature. */
    val swipeUpToSearch: Boolean = false,
    /** Swiping down with two fingers on home opens the notifications. A Pro feature. */
    val swipeDownForNotifications: Boolean = false,
    /** Swiping right with two fingers on the lens opens the Google app. A Pro feature. */
    val swipeRightForGoogle: Boolean = false,
) {

    /** Clamps every ranged value into its allowed range. */
    fun normalized(): LauncherSettings = copy(
        iconSizeDp = iconSizeDp.coerceIn(ICON_SIZE_RANGE),
        distortionFactor = distortionFactor.coerceIn(DISTORTION_RANGE),
        bubbleRadiusDp = bubbleRadiusDp.coerceIn(BUBBLE_RADIUS_RANGE),
        bubbleMagnification = bubbleMagnification.coerceIn(BUBBLE_MAGNIFICATION_RANGE),
        scaleFactor = scaleFactor.coerceIn(SCALE_RANGE),
        animationDurationMs = animationDurationMs.coerceIn(ANIMATION_DURATION_RANGE),
        holdDelayMs = holdDelayMs.coerceIn(HOLD_DELAY_RANGE),
    )

    /** Restores the lens parameters only. */
    fun withDefaultLens(): LauncherSettings = copy(
        iconSizeDp = DEFAULT_ICON_SIZE_DP,
        distortionFactor = DEFAULT_DISTORTION_FACTOR,
        scaleFactor = DEFAULT_SCALE_FACTOR,
        animationDurationMs = DEFAULT_ANIMATION_DURATION_MS,
        lensType = LensType.FULL_SCREEN,
        bubbleRadiusDp = DEFAULT_BUBBLE_RADIUS_DP,
        bubbleMagnification = DEFAULT_BUBBLE_MAGNIFICATION,
    )

    /** Restores the appearance settings only: theme, background, colors, icon shape, icon pack and monochrome. */
    fun withDefaultAppearance(): LauncherSettings = LauncherSettings().let { d ->
        copy(
            themeMode = d.themeMode,
            background = d.background,
            backgroundColor = d.backgroundColor,
            highlightColor = d.highlightColor,
            iconShape = d.iconShape,
            iconPack = d.iconPack,
            monochromeIcons = d.monochromeIcons,
        )
    }

    /**
     * Restores the home settings only: the widgets page, the app menu on the lens, single-app groups, the scrim, the
     * buttons and gestures.
     */
    fun withDefaultHome(): LauncherSettings = LauncherSettings().let { d ->
        copy(
            widgetsPage = d.widgetsPage,
            lensAppMenu = d.lensAppMenu,
            holdDelayMs = d.holdDelayMs,
            groupSingleApps = d.groupSingleApps,
            wallpaperScrim = d.wallpaperScrim,
            searchButton = d.searchButton,
            settingsButton = d.settingsButton,
            googleButton = d.googleButton,
            swipeUpToSearch = d.swipeUpToSearch,
            swipeDownForNotifications = d.swipeDownForNotifications,
            swipeRightForGoogle = d.swipeRightForGoogle,
        )
    }

    /** Restores the feedback and display settings only. */
    fun withDefaultFeedback(): LauncherSettings = LauncherSettings().let { d ->
        copy(
            hapticOnHover = d.hapticOnHover,
            hapticOnLaunch = d.hapticOnLaunch,
            showNameOnHover = d.showNameOnHover,
            lensNames = d.lensNames,
            showNewAppTag = d.showNewAppTag,
            notificationDots = d.notificationDots,
            notificationCounts = d.notificationCounts,
            showTouchSelection = d.showTouchSelection,
        )
    }

    companion object {
        const val DEFAULT_ICON_SIZE_DP = 18f
        const val DEFAULT_DISTORTION_FACTOR = 2.5f
        const val DEFAULT_SCALE_FACTOR = 1f
        const val DEFAULT_ANIMATION_DURATION_MS = 200
        const val DEFAULT_BUBBLE_RADIUS_DP = 300f
        const val DEFAULT_BUBBLE_MAGNIFICATION = 2.5f

        val ICON_SIZE_RANGE = 10f..55f
        val DISTORTION_RANGE = 0.5f..5f
        val SCALE_RANGE = 1f..3.5f
        val ANIMATION_DURATION_RANGE = 100..400
        val BUBBLE_RADIUS_RANGE = 100f..400f

        /**
         * Above 3 the icons two thirds of the way out shrink below a third of their size; the bubble would fold over
         * itself from 4 (see LensCalculator.polarMagnification).
         */
        val BUBBLE_MAGNIFICATION_RANGE = 1.5f..3f
        const val DEFAULT_HOLD_DELAY_MS = 500
        val HOLD_DELAY_RANGE = 300..1000

        /** An app counts as new for this long after install, until it is first opened. */
        const val NEW_APP_DURATION_MS = 12L * 60 * 60 * 1000
    }
}

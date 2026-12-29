package nickrout.lenslauncher.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

interface SettingsRepository {
    val settings: Flow<LauncherSettings>

    /** Atomically applies [transform]; the result is clamped before being stored. */
    suspend fun update(transform: (LauncherSettings) -> LauncherSettings)
}

@Singleton
class DataStoreSettingsRepository @Inject constructor(private val dataStore: DataStore<Preferences>) :
    SettingsRepository {

    override val settings: Flow<LauncherSettings> = dataStore.data
        .map { it.toSettings() }
        .distinctUntilChanged()

    override suspend fun update(transform: (LauncherSettings) -> LauncherSettings) {
        dataStore.edit { prefs ->
            val updated = transform(prefs.toSettings()).normalized()
            prefs.write(updated)
        }
    }

    private fun Preferences.toSettings(): LauncherSettings {
        val defaults = LauncherSettings()
        return LauncherSettings(
            iconSizeDp = this[Keys.ICON_SIZE] ?: defaults.iconSizeDp,
            distortionFactor = this[Keys.DISTORTION] ?: defaults.distortionFactor,
            scaleFactor = this[Keys.SCALE] ?: defaults.scaleFactor,
            animationDurationMs = this[Keys.ANIMATION] ?: defaults.animationDurationMs,
            lensType = enumOrDefault(this[Keys.LENS_TYPE], defaults.lensType),
            bubbleRadiusDp = this[Keys.BUBBLE_RADIUS] ?: defaults.bubbleRadiusDp,
            bubbleMagnification = this[Keys.BUBBLE_MAGNIFICATION] ?: defaults.bubbleMagnification,
            hapticOnHover = this[Keys.HAPTIC_HOVER] ?: defaults.hapticOnHover,
            hapticOnLaunch = this[Keys.HAPTIC_LAUNCH] ?: defaults.hapticOnLaunch,
            showNameOnHover = this[Keys.SHOW_NAME] ?: defaults.showNameOnHover,
            lensNames = enumOrDefault(this[Keys.LENS_NAMES], defaults.lensNames),
            showNewAppTag = this[Keys.SHOW_NEW_TAG] ?: defaults.showNewAppTag,
            notificationDots = this[Keys.NOTIFICATION_DOTS] ?: defaults.notificationDots,
            notificationCounts = this[Keys.NOTIFICATION_COUNTS] ?: defaults.notificationCounts,
            showTouchSelection = this[Keys.SHOW_TOUCH] ?: defaults.showTouchSelection,
            background = enumOrDefault(this[Keys.BACKGROUND], defaults.background),
            backgroundColor = this[Keys.BACKGROUND_COLOR],
            highlightColor = this[Keys.HIGHLIGHT_COLOR],
            iconShape = enumOrDefault(this[Keys.ICON_SHAPE], defaults.iconShape),
            iconPack = this[Keys.ICON_PACK],
            monochromeIcons = this[Keys.MONOCHROME_ICONS] ?: defaults.monochromeIcons,
            sortType = enumOrDefault(this[Keys.SORT], defaults.sortType),
            grouping = enumOrDefault(this[Keys.GROUPING], defaults.grouping),
            groupSingleApps = this[Keys.GROUP_SINGLE_APPS] ?: defaults.groupSingleApps,
            themeMode = enumOrDefault(this[Keys.THEME], defaults.themeMode),
            lensAppMenu = this[Keys.LENS_APP_MENU] ?: defaults.lensAppMenu,
            holdDelayMs = this[Keys.HOLD_DELAY] ?: defaults.holdDelayMs,
            widgetsPage = this[Keys.WIDGETS_PAGE] ?: defaults.widgetsPage,
            searchButton = this[Keys.SEARCH_BUTTON] ?: defaults.searchButton,
            settingsButton = this[Keys.SETTINGS_BUTTON] ?: defaults.settingsButton,
            googleButton = this[Keys.GOOGLE_BUTTON] ?: defaults.googleButton,
            wallpaperScrim = this[Keys.WALLPAPER_SCRIM] ?: defaults.wallpaperScrim,
            swipeUpToSearch = this[Keys.SWIPE_UP_TO_SEARCH] ?: defaults.swipeUpToSearch,
            swipeDownForNotifications = this[Keys.SWIPE_DOWN_FOR_NOTIFICATIONS] ?: defaults.swipeDownForNotifications,
            swipeRightForGoogle = this[Keys.SWIPE_RIGHT_FOR_GOOGLE] ?: defaults.swipeRightForGoogle,
        ).normalized()
    }

    private fun MutablePreferences.write(s: LauncherSettings) {
        this[Keys.ICON_SIZE] = s.iconSizeDp
        this[Keys.DISTORTION] = s.distortionFactor
        this[Keys.SCALE] = s.scaleFactor
        this[Keys.ANIMATION] = s.animationDurationMs
        this[Keys.LENS_TYPE] = s.lensType.name
        this[Keys.BUBBLE_RADIUS] = s.bubbleRadiusDp
        this[Keys.BUBBLE_MAGNIFICATION] = s.bubbleMagnification
        this[Keys.HAPTIC_HOVER] = s.hapticOnHover
        this[Keys.HAPTIC_LAUNCH] = s.hapticOnLaunch
        this[Keys.SHOW_NAME] = s.showNameOnHover
        this[Keys.LENS_NAMES] = s.lensNames.name
        this[Keys.SHOW_NEW_TAG] = s.showNewAppTag
        this[Keys.NOTIFICATION_DOTS] = s.notificationDots
        this[Keys.NOTIFICATION_COUNTS] = s.notificationCounts
        this[Keys.SHOW_TOUCH] = s.showTouchSelection
        this[Keys.BACKGROUND] = s.background.name
        setOrRemove(Keys.BACKGROUND_COLOR, s.backgroundColor)
        setOrRemove(Keys.HIGHLIGHT_COLOR, s.highlightColor)
        this[Keys.ICON_SHAPE] = s.iconShape.name
        setOrRemove(Keys.ICON_PACK, s.iconPack)
        this[Keys.MONOCHROME_ICONS] = s.monochromeIcons
        this[Keys.SORT] = s.sortType.name
        this[Keys.GROUPING] = s.grouping.name
        this[Keys.GROUP_SINGLE_APPS] = s.groupSingleApps
        this[Keys.THEME] = s.themeMode.name
        this[Keys.LENS_APP_MENU] = s.lensAppMenu
        this[Keys.HOLD_DELAY] = s.holdDelayMs
        this[Keys.WIDGETS_PAGE] = s.widgetsPage
        this[Keys.SEARCH_BUTTON] = s.searchButton
        this[Keys.SETTINGS_BUTTON] = s.settingsButton
        this[Keys.GOOGLE_BUTTON] = s.googleButton
        this[Keys.WALLPAPER_SCRIM] = s.wallpaperScrim
        this[Keys.SWIPE_UP_TO_SEARCH] = s.swipeUpToSearch
        this[Keys.SWIPE_DOWN_FOR_NOTIFICATIONS] = s.swipeDownForNotifications
        this[Keys.SWIPE_RIGHT_FOR_GOOGLE] = s.swipeRightForGoogle
    }

    private fun <T : Any> MutablePreferences.setOrRemove(key: Preferences.Key<T>, value: T?) {
        if (value == null) remove(key) else this[key] = value
    }

    private inline fun <reified E : Enum<E>> enumOrDefault(name: String?, default: E): E =
        name?.let { runCatching { enumValueOf<E>(it) }.getOrNull() } ?: default

    private object Keys {
        val ICON_SIZE = floatPreferencesKey("icon_size_dp")
        val DISTORTION = floatPreferencesKey("distortion_factor")
        val SCALE = floatPreferencesKey("scale_factor")
        val ANIMATION = intPreferencesKey("animation_duration_ms")
        val HAPTIC_HOVER = booleanPreferencesKey("haptic_on_hover")
        val HAPTIC_LAUNCH = booleanPreferencesKey("haptic_on_launch")
        val SHOW_NAME = booleanPreferencesKey("show_name_on_hover")
        val LENS_NAMES = stringPreferencesKey("lens_names")
        val LENS_TYPE = stringPreferencesKey("lens_type")
        val BUBBLE_RADIUS = floatPreferencesKey("bubble_radius_dp")
        val BUBBLE_MAGNIFICATION = floatPreferencesKey("bubble_magnification")
        val SHOW_NEW_TAG = booleanPreferencesKey("show_new_app_tag")
        val NOTIFICATION_DOTS = booleanPreferencesKey("notification_dots")
        val NOTIFICATION_COUNTS = booleanPreferencesKey("notification_counts")
        val SHOW_TOUCH = booleanPreferencesKey("show_touch_selection")
        val BACKGROUND = stringPreferencesKey("background")
        val BACKGROUND_COLOR = intPreferencesKey("background_color")
        val HIGHLIGHT_COLOR = intPreferencesKey("highlight_color")
        val ICON_SHAPE = stringPreferencesKey("icon_shape")
        val ICON_PACK = stringPreferencesKey("icon_pack")
        val MONOCHROME_ICONS = booleanPreferencesKey("monochrome_icons")
        val SORT = stringPreferencesKey("sort_type")
        val GROUPING = stringPreferencesKey("grouping")
        val GROUP_SINGLE_APPS = booleanPreferencesKey("group_single_apps")
        val THEME = stringPreferencesKey("theme_mode")
        val LENS_APP_MENU = booleanPreferencesKey("lens_app_menu")
        val HOLD_DELAY = intPreferencesKey("hold_delay_ms")
        val WIDGETS_PAGE = booleanPreferencesKey("widgets_page")
        val SEARCH_BUTTON = booleanPreferencesKey("search_button")
        val SETTINGS_BUTTON = booleanPreferencesKey("settings_button")
        val GOOGLE_BUTTON = booleanPreferencesKey("google_button")
        val WALLPAPER_SCRIM = booleanPreferencesKey("wallpaper_scrim")
        val SWIPE_UP_TO_SEARCH = booleanPreferencesKey("swipe_up_to_search")
        val SWIPE_DOWN_FOR_NOTIFICATIONS = booleanPreferencesKey("swipe_down_for_notifications")
        val SWIPE_RIGHT_FOR_GOOGLE = booleanPreferencesKey("swipe_right_for_google")
    }
}

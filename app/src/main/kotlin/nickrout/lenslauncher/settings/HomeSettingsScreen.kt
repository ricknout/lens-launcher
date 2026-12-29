package nickrout.lenslauncher.settings

import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import kotlin.math.roundToInt
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.settings.BackgroundMode
import nickrout.lenslauncher.data.settings.GroupingType
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.home.NotificationShade
import nickrout.lenslauncher.settings.components.ResetDefaultsButton
import nickrout.lenslauncher.settings.components.SettingRow
import nickrout.lenslauncher.settings.components.SettingsScaffold
import nickrout.lenslauncher.settings.components.SliderItem
import nickrout.lenslauncher.settings.components.SwitchItem
import nickrout.lenslauncher.settings.components.groupHeader
import nickrout.lenslauncher.settings.pro.ProChip
import nickrout.lenslauncher.settings.pro.ProFeature

/**
 * Settings → Home: how the home screen behaves beyond the lens itself: the widgets page, the app menu on the lens,
 * search and two-finger gestures, all Pro features. Without Pro each row carries a Pro chip and opens the Pro sheet
 * ([onLocked]). The swipe for notifications is offered only where Android lets it open them
 * ([notificationsAvailable]), and the Google button and swipe only where the Google app is installed
 * ([googleAvailable]).
 */
@Composable
fun HomeSettingsScreen(
    settings: LauncherSettings,
    proLocked: Boolean,
    onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onLocked: (ProFeature) -> Unit,
    onBack: () -> Unit,
    onReset: () -> Unit = {},
    notificationsAvailable: Boolean = NotificationShade.available,
    googleAvailable: Boolean = true,
) {
    val buttonsHeader = stringResource(R.string.group_home_buttons)
    val gesturesHeader = stringResource(R.string.group_gestures)
    SettingsScaffold(
        title = stringResource(R.string.category_home),
        onBack = onBack,
        actions = {
            ResetDefaultsButton(
                stringResource(R.string.reset_home_message),
                enabled = settings.withDefaultHome() != settings,
                onReset = onReset,
            )
        },
    ) {
        item(key = "widgets-page") {
            ProSwitch(
                title = stringResource(R.string.setting_widgets_page),
                summary = stringResource(R.string.setting_widgets_page_summary),
                checked = settings.widgetsPage,
                locked = proLocked,
                onCheckedChange = { v -> onUpdate { it.copy(widgetsPage = v) } },
                onLocked = { onLocked(ProFeature.WIDGETS) },
            )
        }
        item(key = "lens-menu") {
            ProSwitch(
                title = stringResource(R.string.setting_lens_menu),
                summary = stringResource(R.string.setting_lens_menu_summary),
                checked = settings.lensAppMenu,
                locked = proLocked,
                onCheckedChange = { v -> onUpdate { it.copy(lensAppMenu = v) } },
                onLocked = { onLocked(ProFeature.LENS_APP_MENU) },
            )
        }
        item(key = "hold-delay") {
            val range = LauncherSettings.HOLD_DELAY_RANGE
            SliderItem(
                title = stringResource(R.string.setting_hold_delay),
                summary = stringResource(R.string.setting_hold_delay_summary),
                value = settings.holdDelayMs.toFloat(),
                range = range.first.toFloat()..range.last.toFloat(),
                step = HOLD_DELAY_STEP_MS,
                valueLabel = { stringResource(R.string.value_ms, it.roundToInt()) },
                onValueChangeFinished = { v -> onUpdate { it.copy(holdDelayMs = v.roundToInt()) } },
            )
        }
        val grouped = settings.grouping != GroupingType.NONE && !(settings.grouping.isPro && proLocked)
        if (grouped) {
            item(key = "group-single-apps") {
                SwitchItem(
                    title = stringResource(R.string.setting_group_single_apps),
                    summary = stringResource(R.string.setting_group_single_apps_summary),
                    checked = settings.groupSingleApps,
                    onCheckedChange = { v -> onUpdate { it.copy(groupSingleApps = v) } },
                )
            }
        }
        item(key = "wallpaper-scrim") {
            SwitchItem(
                title = stringResource(R.string.setting_wallpaper_scrim),
                summary = stringResource(R.string.setting_wallpaper_scrim_summary),
                checked = settings.wallpaperScrim,
                // It shades the wallpaper only, not a background color.
                enabled = settings.background == BackgroundMode.WALLPAPER,
                onCheckedChange = { v -> onUpdate { it.copy(wallpaperScrim = v) } },
            )
        }
        groupHeader(buttonsHeader)
        item(key = "search-button") {
            ProSwitch(
                title = stringResource(R.string.setting_search_button),
                summary = stringResource(R.string.setting_search_button_summary),
                checked = settings.searchButton,
                locked = proLocked,
                onCheckedChange = { v -> onUpdate { it.copy(searchButton = v) } },
                onLocked = { onLocked(ProFeature.GESTURES) },
            )
        }
        if (googleAvailable) {
            item(key = "google-button") {
                ProSwitch(
                    title = stringResource(R.string.setting_google_button),
                    summary = stringResource(R.string.setting_google_button_summary),
                    checked = settings.googleButton,
                    locked = proLocked,
                    onCheckedChange = { v -> onUpdate { it.copy(googleButton = v) } },
                    onLocked = { onLocked(ProFeature.GESTURES) },
                )
            }
        }
        item(key = "settings-button") {
            ProSwitch(
                title = stringResource(R.string.setting_settings_button),
                summary = stringResource(R.string.setting_settings_button_summary),
                checked = settings.settingsButton,
                locked = proLocked,
                onCheckedChange = { v -> onUpdate { it.copy(settingsButton = v) } },
                onLocked = { onLocked(ProFeature.GESTURES) },
            )
        }
        groupHeader(gesturesHeader)
        item(key = "swipe-up") {
            ProSwitch(
                title = stringResource(R.string.setting_swipe_up),
                summary = stringResource(R.string.setting_two_fingers_summary),
                checked = settings.swipeUpToSearch,
                locked = proLocked,
                onCheckedChange = { v -> onUpdate { it.copy(swipeUpToSearch = v) } },
                onLocked = { onLocked(ProFeature.GESTURES) },
            )
        }
        if (notificationsAvailable) {
            item(key = "swipe-down") {
                ProSwitch(
                    title = stringResource(R.string.setting_swipe_down),
                    summary = stringResource(R.string.setting_two_fingers_summary),
                    checked = settings.swipeDownForNotifications,
                    locked = proLocked,
                    onCheckedChange = { v -> onUpdate { it.copy(swipeDownForNotifications = v) } },
                    onLocked = { onLocked(ProFeature.GESTURES) },
                )
            }
        }
        if (googleAvailable) {
            item(key = "swipe-right") {
                ProSwitch(
                    title = stringResource(R.string.setting_swipe_right),
                    summary = stringResource(R.string.setting_swipe_right_summary),
                    checked = settings.swipeRightForGoogle,
                    locked = proLocked,
                    onCheckedChange = { v -> onUpdate { it.copy(swipeRightForGoogle = v) } },
                    onLocked = { onLocked(ProFeature.GESTURES) },
                )
            }
        }
    }
}

/** A switch for a Pro feature, or while it's [locked], a row with a Pro chip that opens the Pro sheet. */
@Composable
internal fun ProSwitch(
    title: String,
    summary: String,
    checked: Boolean,
    locked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onLocked: () -> Unit,
    enabled: Boolean = true,
) {
    if (locked) {
        SettingRow(
            title = title,
            summary = { Text(summary) },
            trailing = { ProChip() },
            modifier = Modifier.clickable(onClick = onLocked),
        )
    } else {
        SwitchItem(title, checked, onCheckedChange, summary = summary, enabled = enabled)
    }
}

private const val HOLD_DELAY_STEP_MS = 50f

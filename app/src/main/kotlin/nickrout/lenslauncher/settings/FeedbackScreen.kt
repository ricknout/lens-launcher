package nickrout.lenslauncher.settings

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.data.settings.LensNames
import nickrout.lenslauncher.settings.components.ChoiceItem
import nickrout.lenslauncher.settings.components.ResetDefaultsButton
import nickrout.lenslauncher.settings.components.SettingsScaffold
import nickrout.lenslauncher.settings.components.SwitchItem
import nickrout.lenslauncher.settings.components.groupHeader
import nickrout.lenslauncher.settings.pro.ProFeature

/**
 * Haptics and what the lens shows. Notification dots need notification access: turning them on without it opens
 * Android's screen to give it ([onRequestNotificationAccess]), and until then they show as off, saying so. Their counts
 * are a Pro feature ([proLocked], [onLocked]).
 */
@Composable
fun FeedbackScreen(
    settings: LauncherSettings,
    onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
    proLocked: Boolean = true,
    onLocked: (ProFeature) -> Unit = {},
    notificationAccess: Boolean = false,
    onRequestNotificationAccess: () -> Unit = {},
) {
    val haptics = stringResource(R.string.setting_haptic_hover)
    val hapticsHeader = stringResource(R.string.group_haptics)
    val displayHeader = stringResource(R.string.group_display)
    SettingsScaffold(
        title = stringResource(R.string.category_feedback),
        onBack = onBack,
        actions = {
            ResetDefaultsButton(
                stringResource(R.string.reset_feedback_message),
                enabled = settings.withDefaultFeedback() != settings,
                onReset = onReset,
            )
        },
    ) {
        groupHeader(hapticsHeader)
        item(key = "haptic-hover") {
            SwitchItem(haptics, settings.hapticOnHover, { v -> onUpdate { it.copy(hapticOnHover = v) } })
        }
        item(key = "haptic-launch") {
            SwitchItem(
                stringResource(R.string.setting_haptic_launch),
                settings.hapticOnLaunch,
                { v -> onUpdate { it.copy(hapticOnLaunch = v) } },
            )
        }
        groupHeader(displayHeader)
        item(key = "show-name") {
            SwitchItem(
                stringResource(R.string.setting_show_name),
                settings.showNameOnHover,
                { v -> onUpdate { it.copy(showNameOnHover = v) } },
            )
        }
        item(key = "lens-names") {
            ChoiceItem(
                title = stringResource(R.string.setting_lens_names),
                options = listOf(
                    LensNames.NONE to stringResource(R.string.lens_names_none),
                    LensNames.GROUPS to stringResource(R.string.lens_names_groups),
                    LensNames.ALL to stringResource(R.string.lens_names_all),
                ),
                selected = settings.lensNames,
                onSelect = { names -> onUpdate { it.copy(lensNames = names) } },
            )
        }
        item(key = "new-tag") {
            SwitchItem(
                title = stringResource(R.string.setting_show_new_tag),
                summary = stringResource(R.string.setting_show_new_tag_summary),
                checked = settings.showNewAppTag,
                onCheckedChange = { v -> onUpdate { it.copy(showNewAppTag = v) } },
            )
        }
        item(key = "notification-dots") {
            val dots = settings.notificationDots && notificationAccess
            SwitchItem(
                title = stringResource(R.string.setting_notification_dots),
                summary = stringResource(
                    if (settings.notificationDots && !notificationAccess) {
                        R.string.setting_notification_dots_access
                    } else {
                        R.string.setting_notification_dots_summary
                    },
                ),
                checked = dots,
                onCheckedChange = { v ->
                    onUpdate { it.copy(notificationDots = v) }
                    if (v && !notificationAccess) onRequestNotificationAccess()
                },
            )
        }
        item(key = "notification-counts") {
            ProSwitch(
                title = stringResource(R.string.setting_notification_counts),
                summary = stringResource(R.string.setting_notification_counts_summary),
                checked = settings.notificationCounts,
                locked = proLocked,
                enabled = settings.notificationDots && notificationAccess,
                onCheckedChange = { v -> onUpdate { it.copy(notificationCounts = v) } },
                onLocked = { onLocked(ProFeature.NOTIFICATION_COUNTS) },
            )
        }
        item(key = "touch") {
            SwitchItem(
                stringResource(R.string.setting_show_touch),
                settings.showTouchSelection,
                { v -> onUpdate { it.copy(showTouchSelection = v) } },
            )
        }
    }
}

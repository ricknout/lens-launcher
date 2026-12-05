package nickrout.lenslauncher.settings

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.settings.components.SettingsScaffold
import nickrout.lenslauncher.settings.components.SwitchItem
import nickrout.lenslauncher.settings.components.groupHeader

@Composable
fun FeedbackScreen(
    settings: LauncherSettings,
    onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
) {
    val haptics = stringResource(R.string.setting_haptic_hover)
    val hapticsHeader = stringResource(R.string.group_haptics)
    val displayHeader = stringResource(R.string.group_display)
    SettingsScaffold(
        title = stringResource(R.string.category_feedback),
        onBack = onBack,
        actions = { TextButton(onClick = onReset) { Text(stringResource(R.string.reset_defaults)) } },
    ) {
        groupHeader(hapticsHeader)
        item(key = "haptic-hover") {
            SwitchItem(haptics, settings.hapticOnHover, { v -> onUpdate { it.copy(hapticOnHover = v) } }, 0, 2)
        }
        item(key = "haptic-launch") {
            SwitchItem(
                stringResource(R.string.setting_haptic_launch),
                settings.hapticOnLaunch,
                { v -> onUpdate { it.copy(hapticOnLaunch = v) } },
                1,
                2,
            )
        }
        groupHeader(displayHeader)
        item(key = "show-name") {
            SwitchItem(
                stringResource(R.string.setting_show_name),
                settings.showNameOnHover,
                { v -> onUpdate { it.copy(showNameOnHover = v) } },
                0,
                3,
            )
        }
        item(key = "new-tag") {
            SwitchItem(
                title = stringResource(R.string.setting_show_new_tag),
                summary = stringResource(R.string.setting_show_new_tag_summary),
                checked = settings.showNewAppTag,
                onCheckedChange = { v -> onUpdate { it.copy(showNewAppTag = v) } },
                index = 1,
                count = 3,
            )
        }
        item(key = "touch") {
            SwitchItem(
                stringResource(R.string.setting_show_touch),
                settings.showTouchSelection,
                { v -> onUpdate { it.copy(showTouchSelection = v) } },
                2,
                3,
            )
        }
    }
}

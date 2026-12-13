package nickrout.lenslauncher.settings

import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import kotlin.math.roundToInt
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.settings.components.ResetDefaultsButton
import nickrout.lenslauncher.settings.components.SettingRow
import nickrout.lenslauncher.settings.components.SettingsScaffold
import nickrout.lenslauncher.settings.components.SliderItem
import nickrout.lenslauncher.settings.components.SwitchItem
import nickrout.lenslauncher.settings.pro.ProChip
import nickrout.lenslauncher.settings.pro.ProFeature

/**
 * Settings → Home: how the home screen behaves beyond the lens itself: the widgets page and the app menu on the lens,
 * both Pro features. Without Pro each row carries a Pro chip and opens the Pro sheet ([onLocked]).
 */
@Composable
fun HomeSettingsScreen(
    settings: LauncherSettings,
    proLocked: Boolean,
    onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onLocked: (ProFeature) -> Unit,
    onBack: () -> Unit,
    onReset: () -> Unit = {},
) {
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
        if (!proLocked && settings.lensAppMenu) {
            item(key = "hold-delay") {
                val range = LauncherSettings.HOLD_DELAY_RANGE
                SliderItem(
                    title = stringResource(R.string.setting_hold_delay),
                    value = settings.holdDelayMs.toFloat(),
                    range = range.first.toFloat()..range.last.toFloat(),
                    step = HOLD_DELAY_STEP_MS,
                    valueLabel = { stringResource(R.string.value_ms, it.roundToInt()) },
                    onValueChangeFinished = { v -> onUpdate { it.copy(holdDelayMs = v.roundToInt()) } },
                )
            }
        }
    }
}

/** A switch for a Pro feature, or while it's [locked], a row with a Pro chip that opens the Pro sheet. */
@Composable
private fun ProSwitch(
    title: String,
    summary: String,
    checked: Boolean,
    locked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onLocked: () -> Unit,
) {
    if (locked) {
        SettingRow(
            title = title,
            summary = { Text(summary) },
            trailing = { ProChip() },
            modifier = Modifier.clickable(onClick = onLocked),
        )
    } else {
        SwitchItem(title, checked, onCheckedChange, summary = summary)
    }
}

private const val HOLD_DELAY_STEP_MS = 50f

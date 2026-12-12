package nickrout.lenslauncher.settings

import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import kotlin.math.roundToInt
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.settings.components.SettingRow
import nickrout.lenslauncher.settings.components.SettingsScaffold
import nickrout.lenslauncher.settings.components.SliderItem
import nickrout.lenslauncher.settings.components.SwitchItem
import nickrout.lenslauncher.settings.pro.ProChip
import nickrout.lenslauncher.settings.pro.ProFeature

/**
 * Settings → Home: how the home screen behaves beyond the lens itself. For now, the app menu on the lens, a Pro
 * feature: without Pro its row carries a Pro chip and opens the Pro sheet ([onLocked]).
 */
@Composable
fun HomeSettingsScreen(
    settings: LauncherSettings,
    proLocked: Boolean,
    onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onLocked: (ProFeature) -> Unit,
    onBack: () -> Unit,
) {
    val title = stringResource(R.string.setting_lens_menu)
    val summary = stringResource(R.string.setting_lens_menu_summary)
    SettingsScaffold(title = stringResource(R.string.category_home), onBack = onBack) {
        item(key = "lens-menu") {
            if (proLocked) {
                SettingRow(
                    title = title,
                    summary = { Text(summary) },
                    trailing = { ProChip() },
                    modifier = Modifier.clickable { onLocked(ProFeature.LENS_APP_MENU) },
                )
            } else {
                SwitchItem(title, settings.lensAppMenu, { v ->
                    onUpdate { it.copy(lensAppMenu = v) }
                }, summary = summary)
            }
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

private const val HOLD_DELAY_STEP_MS = 50f

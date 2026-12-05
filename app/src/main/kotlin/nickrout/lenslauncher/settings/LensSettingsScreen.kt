package nickrout.lenslauncher.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.lens.LensPreview
import nickrout.lenslauncher.lens.toLensStyle
import nickrout.lenslauncher.settings.components.SettingsScaffold
import nickrout.lenslauncher.settings.components.SliderItem

@Composable
fun LensSettingsScreen(
    settings: LauncherSettings,
    onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resetMessage = stringResource(R.string.reset_done)
    // Live values while a slider is dragged, so the preview tracks the finger before the value is saved.
    var draft by remember(settings) { mutableStateOf(settings) }

    SettingsScaffold(
        title = stringResource(R.string.category_lens),
        onBack = onBack,
        snackbarHostState = snackbar,
        actions = {
            TextButton(onClick = {
                onReset()
                scope.launch { snackbar.showSnackbar(resetMessage) }
            }) { Text(stringResource(R.string.reset_defaults)) }
        },
    ) {
        item(key = "preview") {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                // A light card with dark dots in light theme and the reverse in dark, a step up from the page and rows, with
                // the dots in primary to stay on brand (5.2:1 light, 7.2:1 dark in the fallback scheme).
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            ) {
                LensPreview(
                    style = draft.toLensStyle(MaterialTheme.colorScheme),
                    color = MaterialTheme.colorScheme.primary,
                    contentDescription = stringResource(R.string.lens_preview_description),
                    modifier = Modifier.fillMaxWidth().height(320.dp),
                )
            }
        }
        item(key = "icon-size") {
            SliderItem(
                title = stringResource(R.string.setting_icon_size),
                value = settings.iconSizeDp,
                range = LauncherSettings.ICON_SIZE_RANGE,
                step = 1f,
                valueLabel = { stringResource(R.string.value_dp, it.roundToInt().toString()) },
                onValueChange = { draft = draft.copy(iconSizeDp = it) },
                onValueChangeFinished = { v -> onUpdate { it.copy(iconSizeDp = v.roundToInt().toFloat()) } },
                index = 0,
                count = 4,
            )
        }
        item(key = "distortion") {
            SliderItem(
                title = stringResource(R.string.setting_distortion),
                value = settings.distortionFactor,
                range = LauncherSettings.DISTORTION_RANGE,
                step = 0.5f,
                valueLabel = { stringResource(R.string.value_factor, it.oneDecimal()) },
                onValueChange = { draft = draft.copy(distortionFactor = it) },
                onValueChangeFinished = { v -> onUpdate { it.copy(distortionFactor = v.halfStep()) } },
                index = 1,
                count = 4,
            )
        }
        item(key = "scale") {
            SliderItem(
                title = stringResource(R.string.setting_scale),
                value = settings.scaleFactor,
                range = LauncherSettings.SCALE_RANGE,
                step = 0.5f,
                valueLabel = { stringResource(R.string.value_factor, it.oneDecimal()) },
                onValueChange = { draft = draft.copy(scaleFactor = it) },
                onValueChangeFinished = { v -> onUpdate { it.copy(scaleFactor = v.halfStep()) } },
                index = 2,
                count = 4,
            )
        }
        item(key = "animation") {
            val range = LauncherSettings.ANIMATION_DURATION_RANGE
            SliderItem(
                title = stringResource(R.string.setting_animation),
                value = settings.animationDurationMs.toFloat(),
                range = range.first.toFloat()..range.last.toFloat(),
                step = 50f,
                valueLabel = { stringResource(R.string.value_ms, it.roundToInt()) },
                onValueChangeFinished = { v -> onUpdate { it.copy(animationDurationMs = v.roundToInt()) } },
                index = 3,
                count = 4,
            )
        }
    }
}

private fun Float.halfStep(): Float = (this * 2).roundToInt() / 2f

private fun Float.oneDecimal(): String = String.format(Locale.getDefault(), "%.1f", this)

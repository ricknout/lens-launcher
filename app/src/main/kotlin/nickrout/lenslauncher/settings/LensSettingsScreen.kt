package nickrout.lenslauncher.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.lens.LensPreview
import nickrout.lenslauncher.lens.LensType
import nickrout.lenslauncher.lens.toLensStyle
import nickrout.lenslauncher.settings.components.GridUnit
import nickrout.lenslauncher.settings.components.PageMargin
import nickrout.lenslauncher.settings.components.ResetDefaultsButton
import nickrout.lenslauncher.settings.components.SettingsScaffold
import nickrout.lenslauncher.settings.components.SliderItem
import nickrout.lenslauncher.settings.pro.ProFeature

@Composable
fun LensSettingsScreen(
    settings: LauncherSettings,
    onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
    proLocked: Boolean = false,
    onLocked: (ProFeature) -> Unit = {},
    homeItemCount: Int? = null,
) {
    // Without Pro, a chosen bubble lens stays saved but the lens is full screen, so that's what the preview shows.
    val bubble = settings.lensType == LensType.BUBBLE && !proLocked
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
            ResetDefaultsButton(
                stringResource(R.string.reset_lens_message),
                enabled = settings.withDefaultLens() != settings,
            ) {
                onReset()
                scope.launch { snackbar.showSnackbar(resetMessage) }
            }
        },
    ) {
        item(key = "preview") {
            // No container: the dots, in primary, sit straight on the page between the margins.
            LensPreview(
                style = draft.toLensStyle(MaterialTheme.colorScheme)
                    .copy(lensType = if (bubble) LensType.BUBBLE else LensType.FULL_SCREEN),
                color = MaterialTheme.colorScheme.primary,
                contentDescription = stringResource(R.string.lens_preview_description),
                homeItemCount = homeItemCount ?: TYPICAL_HOME_ITEM_COUNT,
                modifier = Modifier
                    .padding(start = PageMargin, end = PageMargin, bottom = GridUnit * 3)
                    .fillMaxWidth()
                    .height(GridUnit * 40),
            )
        }
        item(key = "bubble-lens") {
            ProSwitch(
                title = stringResource(R.string.setting_bubble_lens),
                summary = stringResource(R.string.setting_bubble_lens_summary),
                checked = bubble,
                locked = proLocked,
                onCheckedChange = { v ->
                    onUpdate { it.copy(lensType = if (v) LensType.BUBBLE else LensType.FULL_SCREEN) }
                },
                onLocked = { onLocked(ProFeature.BUBBLE_LENS) },
            )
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
            )
        }
        // Distortion shapes the full-screen lens only; the bubble has its own size and magnification instead.
        if (bubble) {
            item(key = "bubble-size") {
                SliderItem(
                    title = stringResource(R.string.setting_bubble_size),
                    value = settings.bubbleRadiusDp,
                    range = LauncherSettings.BUBBLE_RADIUS_RANGE,
                    step = BUBBLE_RADIUS_STEP_DP,
                    valueLabel = { stringResource(R.string.value_dp, it.roundToInt().toString()) },
                    onValueChange = { draft = draft.copy(bubbleRadiusDp = it) },
                    onValueChangeFinished = { v -> onUpdate { it.copy(bubbleRadiusDp = v.roundToInt().toFloat()) } },
                )
            }
            item(key = "bubble-magnification") {
                SliderItem(
                    title = stringResource(R.string.setting_bubble_magnification),
                    value = settings.bubbleMagnification,
                    range = LauncherSettings.BUBBLE_MAGNIFICATION_RANGE,
                    step = 0.1f,
                    valueLabel = { stringResource(R.string.value_factor, it.oneDecimal()) },
                    onValueChange = { draft = draft.copy(bubbleMagnification = it) },
                    onValueChangeFinished = { v -> onUpdate { it.copy(bubbleMagnification = v.tenthStep()) } },
                )
            }
        } else {
            item(key = "distortion") {
                SliderItem(
                    title = stringResource(R.string.setting_distortion),
                    value = settings.distortionFactor,
                    range = LauncherSettings.DISTORTION_RANGE,
                    step = 0.1f,
                    valueLabel = { stringResource(R.string.value_factor, it.oneDecimal()) },
                    onValueChange = { draft = draft.copy(distortionFactor = it) },
                    onValueChangeFinished = { v -> onUpdate { it.copy(distortionFactor = v.tenthStep()) } },
                )
            }
        }
        item(key = "scale") {
            SliderItem(
                title = stringResource(R.string.setting_scale),
                value = settings.scaleFactor,
                range = LauncherSettings.SCALE_RANGE,
                step = 0.1f,
                valueLabel = { stringResource(R.string.value_factor, it.oneDecimal()) },
                onValueChange = { draft = draft.copy(scaleFactor = it) },
                onValueChangeFinished = { v -> onUpdate { it.copy(scaleFactor = v.tenthStep()) } },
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
            )
        }
    }
}

private const val BUBBLE_RADIUS_STEP_DP = 10f

/** What the preview assumes home shows until it knows: a phone with a fair number of apps. */
internal const val TYPICAL_HOME_ITEM_COUNT = 120

private fun Float.tenthStep(): Float = (this * 10).roundToInt() / 10f

private fun Float.oneDecimal(): String = String.format(Locale.getDefault(), "%.1f", this)

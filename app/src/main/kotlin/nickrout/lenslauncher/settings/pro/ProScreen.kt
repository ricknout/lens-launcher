package nickrout.lenslauncher.settings.pro

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.core.view.WindowCompat
import kotlinx.coroutines.flow.Flow
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.pro.ProEvent
import nickrout.lenslauncher.data.pro.ProState
import nickrout.lenslauncher.settings.components.GridUnit
import nickrout.lenslauncher.settings.components.SettingsScaffold
import nickrout.lenslauncher.settings.components.Symbol
import nickrout.lenslauncher.theme.InverseLensTheme

/** Settings → Pro: what Pro unlocks and how to buy it, or a thank-you once it's owned. */
@Composable
fun ProScreen(
    ui: ProUiState,
    onPurchase: () -> Unit,
    onRestore: () -> Unit,
    onBack: () -> Unit,
    events: Flow<ProEvent> = NoProEvents,
) {
    val message = rememberProMessage(events)
    InverseLensTheme {
        SystemBarsFollowBackground()
        SettingsScaffold(
            title = stringResource(R.string.pro_title),
            onBack = onBack,
            actions = { if (ui.state == ProState.PRO) UnlockedCheck() },
            backdrop = { LensBackdrop() },
        ) {
            proItems(ui, message, onPurchase, onRestore)
        }
    }
}

/** Pro's owned mark in the top bar: a check where an action button would sit, but not one to tap. */
@Composable
private fun UnlockedCheck() {
    Box(Modifier.size(GridUnit * 6), contentAlignment = Alignment.Center) {
        Symbol(R.drawable.ic_verified, contentDescription = stringResource(R.string.pro_unlocked))
    }
}

/**
 * Sets the status and navigation bar icons for this theme's background while it's shown, and puts them back after,
 * since [InverseLensTheme] makes Pro the opposite of the rest of settings.
 */
@Composable
private fun SystemBarsFollowBackground() {
    val view = LocalView.current
    val light = MaterialTheme.colorScheme.background.luminance() > 0.5f
    DisposableEffect(view, light) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val before = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = light
        controller?.isAppearanceLightNavigationBars = light
        onDispose {
            if (before != null) {
                controller.isAppearanceLightStatusBars = before
                controller.isAppearanceLightNavigationBars = before
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

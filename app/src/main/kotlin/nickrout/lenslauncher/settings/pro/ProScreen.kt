package nickrout.lenslauncher.settings.pro

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.flow.Flow
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.pro.ProEvent
import nickrout.lenslauncher.settings.components.SettingsScaffold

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
    SettingsScaffold(title = stringResource(R.string.pro_title), onBack = onBack) {
        proItems(ui, message, onPurchase, onRestore)
    }
}

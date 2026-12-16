package nickrout.lenslauncher.settings.pro

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.pro.ProEvent
import nickrout.lenslauncher.data.pro.ProState
import nickrout.lenslauncher.settings.components.GridUnit
import nickrout.lenslauncher.settings.components.LensBottomSheet
import nickrout.lenslauncher.settings.components.MaxContentWidth
import nickrout.lenslauncher.settings.components.PageMargin
import nickrout.lenslauncher.settings.components.SymbolButton
import nickrout.lenslauncher.settings.components.sheetContentPadding
import nickrout.lenslauncher.theme.InverseLensTheme

/**
 * The Pro pitch in a bottom sheet, opened from a locked feature (which leads the list as [first]) or the settings
 * home prompt. It closes itself once Pro is unlocked, leaving the feature ready to use.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProSheet(
    ui: ProUiState,
    onPurchase: () -> Unit,
    onRestore: () -> Unit,
    onDismiss: () -> Unit,
    first: ProFeature? = null,
    events: Flow<ProEvent> = NoProEvents,
) {
    val sheetState =
        rememberBottomSheetState(SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } }
    LaunchedEffect(ui.state) { if (ui.state == ProState.PRO) close() }
    InverseLensTheme {
        LensBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
            ProSheetContent(ui, onPurchase, onRestore, onClose = close, first = first, events = events)
        }
    }
}

/** The sheet's content, apart so it can be shown and tested without a window of its own. Inverted by [ProSheet]. */
@Composable
fun ProSheetContent(
    ui: ProUiState,
    onPurchase: () -> Unit,
    onRestore: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    first: ProFeature? = null,
    events: Flow<ProEvent> = NoProEvents,
) {
    val message = rememberProMessage(events)
    LazyColumn(modifier, contentPadding = sheetContentPadding(bottom = GridUnit * 3)) {
        item(key = "title") {
            // The close button's own padding is taken out of the margin, so its symbol lands on it.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(
                    start = PageMargin,
                    end = PageMargin - CloseButtonInset,
                    bottom =
                        GridUnit * 3,
                ),
            ) {
                Text(
                    stringResource(R.string.pro_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { heading() }.weight(1f),
                )
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) {
                    SymbolButton(R.drawable.ic_close, stringResource(R.string.close), onClose)
                }
            }
        }
        proItems(ui, message, onPurchase, onRestore, first = first)
    }
}

/** An icon button's padding around its 24dp symbol, (48dp - 24dp) / 2. */
private val CloseButtonInset = GridUnit * 1.5f

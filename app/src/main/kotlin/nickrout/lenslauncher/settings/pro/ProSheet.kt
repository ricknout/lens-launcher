package nickrout.lenslauncher.settings.pro

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.pro.ProEvent
import nickrout.lenslauncher.data.pro.ProState
import nickrout.lenslauncher.settings.components.GridUnit
import nickrout.lenslauncher.settings.components.MaxContentWidth
import nickrout.lenslauncher.settings.components.PageMargin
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } }
    LaunchedEffect(ui.state) { if (ui.state == ProState.PRO) close() }
    InverseLensTheme {
        val colors = MaterialTheme.colorScheme
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            sheetMaxWidth = MaxContentWidth,
            containerColor = colors.background,
            contentColor = colors.primary,
            tonalElevation = 0.dp,
            dragHandle = { BottomSheetDefaults.DragHandle(color = colors.secondary) },
        ) {
            ProSheetContent(ui, onPurchase, onRestore, onNotNow = close, first = first, events = events)
        }
    }
}

/** The sheet's content, apart so it can be shown and tested without a window of its own. Inverted by [ProSheet]. */
@Composable
fun ProSheetContent(
    ui: ProUiState,
    onPurchase: () -> Unit,
    onRestore: () -> Unit,
    onNotNow: () -> Unit,
    modifier: Modifier = Modifier,
    first: ProFeature? = null,
    events: Flow<ProEvent> = NoProEvents,
) {
    val message = rememberProMessage(events)
    LazyColumn(modifier, contentPadding = PaddingValues(bottom = GridUnit * 3)) {
        item(key = "title") {
            Text(
                stringResource(R.string.pro_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = PageMargin, end = PageMargin, bottom = GridUnit * 3),
            )
        }
        proItems(ui, message, onPurchase, onRestore, first = first, onNotNow = onNotNow)
    }
}

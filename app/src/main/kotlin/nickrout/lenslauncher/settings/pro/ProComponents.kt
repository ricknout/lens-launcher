package nickrout.lenslauncher.settings.pro

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.pro.ProEvent
import nickrout.lenslauncher.data.pro.ProState
import nickrout.lenslauncher.settings.components.GridUnit
import nickrout.lenslauncher.settings.components.PageMargin
import nickrout.lenslauncher.settings.components.SettingRow
import nickrout.lenslauncher.settings.components.Symbol

/** Marks a Pro feature for free users: "Pro" in the background color on a solid secondary pill. */
@Composable
fun ProChip(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Text(
        stringResource(R.string.pro_chip),
        style = MaterialTheme.typography.bodyLarge,
        color = colors.background,
        modifier = modifier
            .background(colors.secondary, CircleShape)
            .padding(horizontal = GridUnit * 1.5f),
    )
}

/**
 * The Pro pitch, shared by the Pro screen and the Pro sheet: an intro, the purchase actions and the latest [message],
 * then every [ProFeature] (with [first] leading, when a locked feature opened it). The actions come first so they're
 * in view without scrolling. Once Pro is owned it thanks the user instead and offers nothing to buy.
 */
fun LazyListScope.proItems(
    ui: ProUiState,
    message: String?,
    onPurchase: () -> Unit,
    onRestore: () -> Unit,
    first: ProFeature? = null,
    onNotNow: (() -> Unit)? = null,
) {
    val owned = ui.state == ProState.PRO
    item(key = "pro-intro") {
        Text(
            stringResource(if (owned) R.string.pro_intro_owned else R.string.pro_intro),
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.padding(start = PageMargin, end = PageMargin, bottom = GridUnit),
        )
    }
    if (!owned) {
        item(key = "pro-actions") {
            ProActions(ui, message, onPurchase, onRestore, onNotNow)
        }
    }
    val features = listOfNotNull(first) + ProFeature.entries.filter { it != first }
    features.forEach { feature ->
        item(key = "pro-${feature.name}") {
            SettingRow(
                title = stringResource(feature.title),
                summary = { Text(stringResource(feature.summary)) },
                leading = { Symbol(feature.icon, contentDescription = null) },
            )
        }
    }
}

@Composable
private fun ProActions(
    ui: ProUiState,
    message: String?,
    onPurchase: () -> Unit,
    onRestore: () -> Unit,
    onNotNow: (() -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        verticalArrangement = Arrangement.spacedBy(GridUnit * 2),
        // With the rows' own padding, the features start a group's gap below.
        modifier = Modifier.fillMaxWidth().padding(top = GridUnit * 2, bottom = GridUnit * 3),
    ) {
        val note = when {
            ui.state == ProState.PENDING -> R.string.pro_pending
            !ui.purchasable && ui.state != ProState.UNKNOWN -> R.string.pro_unavailable
            else -> null
        }
        if (note != null) {
            Text(stringResource(note), color = colors.secondary, modifier = Modifier.padding(horizontal = PageMargin))
        } else {
            Button(
                onClick = onPurchase,
                enabled = ui.purchasable,
                modifier = Modifier.padding(horizontal = PageMargin).heightIn(min = GridUnit * 6),
            ) {
                Text(
                    ui.price?.let { stringResource(R.string.pro_unlock_price, it) }
                        ?: stringResource(R.string.pro_unlock),
                )
            }
        }
        // The text buttons' own padding is taken out of the margin, so their labels line up with the text above.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = PageMargin - TextButtonInset, end = PageMargin - TextButtonInset),
        ) {
            TextButton(onClick = onRestore) { Text(stringResource(R.string.pro_restore)) }
            if (onNotNow != null) TextButton(onClick = onNotNow) { Text(stringResource(R.string.pro_not_now)) }
        }
        if (message != null) {
            Text(message, color = colors.secondary, modifier = Modifier.padding(horizontal = PageMargin))
        }
    }
}

/** [ButtonDefaults.TextButtonContentPadding]'s horizontal padding. */
private val TextButtonInset = GridUnit * 1.5f

/** The latest [ProEvent] as a message, kept until the next one. */
@Composable
fun rememberProMessage(events: Flow<ProEvent>): String? {
    var message by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(events) {
        events.collect { event ->
            message = when (event) {
                ProEvent.PURCHASE_FAILED -> R.string.pro_purchase_failed
                ProEvent.RESTORED -> R.string.pro_restored
                ProEvent.NOTHING_TO_RESTORE -> R.string.pro_nothing_to_restore
                ProEvent.RESTORE_FAILED -> R.string.pro_restore_failed
            }
        }
    }
    return message?.let { stringResource(it) }
}

/** For screens shown without a repository, such as in tests. */
internal val NoProEvents: Flow<ProEvent> = emptyFlow()

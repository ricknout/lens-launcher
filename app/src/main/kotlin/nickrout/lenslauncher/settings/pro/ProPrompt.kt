package nickrout.lenslauncher.settings.pro

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import nickrout.lenslauncher.R
import nickrout.lenslauncher.settings.components.GridUnit
import nickrout.lenslauncher.settings.components.PageMargin

/**
 * Invites free users to look at Pro, laid out like the default home prompt it replaces once Lens Launcher is the home
 * app: plain text, the page's one filled button, and "Not now" to hide it for a while.
 */
@Composable
fun ProPrompt(onShowPro: () -> Unit, onNotNow: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        verticalArrangement = Arrangement.spacedBy(GridUnit),
        modifier = Modifier.fillMaxWidth().padding(start = PageMargin, end = PageMargin, bottom = GridUnit * 5),
    ) {
        Text(
            stringResource(R.string.pro_prompt_title),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.primary,
        )
        Text(
            stringResource(R.string.pro_prompt_body),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.secondary,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(GridUnit),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = GridUnit * 2),
        ) {
            Button(onClick = onShowPro, modifier = Modifier.heightIn(min = GridUnit * 6)) {
                Text(stringResource(R.string.pro_prompt_action))
            }
            TextButton(onClick = onNotNow) { Text(stringResource(R.string.pro_not_now)) }
        }
    }
}

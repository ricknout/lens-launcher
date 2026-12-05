package nickrout.lenslauncher.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.StarRate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import nickrout.lenslauncher.BuildConfig
import nickrout.lenslauncher.R
import nickrout.lenslauncher.settings.components.NavigationItem
import nickrout.lenslauncher.settings.components.SettingsScaffold

private const val PAPER_URL = "https://drive.google.com/file/d/0B6Nqy9y098RLa2pqNVFUcUhIZXM/view"
private const val SOURCE_URL = "https://github.com/nicholasrout/lens-launcher"
private const val PLAY_URL = "https://play.google.com/store/apps/details?id=nickrout.lenslauncher"

@Composable
fun AboutScreen(onLicenses: () -> Unit, onBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    SettingsScaffold(title = stringResource(R.string.category_about), onBack = onBack) {
        item(key = "header") {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            ) {
                val context = LocalContext.current
                val iconPx = with(LocalDensity.current) { 96.dp.roundToPx() }
                // painterResource can't load adaptive icons, so rasterise the launcher icon.
                val icon = remember(iconPx) {
                    ContextCompat.getDrawable(context, R.mipmap.ic_launcher)!!.toBitmap(iconPx, iconPx).asImageBitmap()
                }
                Image(
                    bitmap = icon,
                    contentDescription = null,
                    modifier = Modifier.size(96.dp).clip(RoundedCornerShape(28.dp)),
                )
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
                Text(
                    stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.about_tagline),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
                listOf(R.string.about_body, R.string.about_algorithm, R.string.about_credits).forEach {
                    Text(
                        stringResource(it),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        val links = listOf(
            Triple(R.string.about_paper, Icons.Rounded.Description) { uriHandler.openUri(PAPER_URL) },
            Triple(R.string.about_source, Icons.Rounded.Code) { uriHandler.openUri(SOURCE_URL) },
            Triple(R.string.about_rate, Icons.Rounded.StarRate) { uriHandler.openUri(PLAY_URL) },
            Triple(R.string.about_licenses, Icons.Rounded.Gavel, onLicenses),
        )
        links.forEachIndexed { index, (title, icon, action) ->
            item(key = title) {
                NavigationItem(
                    title = stringResource(title),
                    leading = { Icon(icon, contentDescription = null) },
                    trailing = if (index < links.lastIndex) {
                        { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null) }
                    } else {
                        null
                    },
                    onClick = action,
                    index = index,
                    count = links.size,
                )
            }
        }
    }
}

package nickrout.lenslauncher.settings

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import nickrout.lenslauncher.BuildConfig
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.apps.IconRenderer
import nickrout.lenslauncher.data.settings.IconShape
import nickrout.lenslauncher.settings.components.AppIcon
import nickrout.lenslauncher.settings.components.GridUnit
import nickrout.lenslauncher.settings.components.NavigationItem
import nickrout.lenslauncher.settings.components.PageMargin
import nickrout.lenslauncher.settings.components.SettingsScaffold
import nickrout.lenslauncher.settings.components.SwitchItem
import nickrout.lenslauncher.settings.components.Symbol
import nickrout.lenslauncher.settings.components.SymbolButton

private const val PAPER_URL =
    "https://github.com/ricknout/lens-launcher/blob/main/resources/graphical_fisheye_views.pdf"
private const val SOURCE_URL = "https://github.com/ricknout/lens-launcher"
private const val PLAY_URL = "https://play.google.com/store/apps/details?id=nickrout.lenslauncher"

@Composable
fun AboutScreen(
    onLicenses: () -> Unit,
    onBack: () -> Unit,
    debugPro: Boolean? = null,
    onDebugProChange: (Boolean) -> Unit = {},
) {
    val uriHandler = LocalUriHandler.current
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val shareText = stringResource(R.string.about_share_text, PLAY_URL)
    val shareTitle = stringResource(R.string.about_share)
    val sheetTitle = stringResource(R.string.about_share_title)
    SettingsScaffold(
        title = stringResource(R.string.category_about),
        onBack = onBack,
        actions = {
            SymbolButton(R.drawable.ic_share, shareTitle, onClick = {
                // EXTRA_TITLE titles the text preview in the Android 10+ share sheet, which ignores chooser titles
                // for ACTION_SEND; the chooser title covers older versions.
                val send = Intent(Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, shareText)
                    .putExtra(Intent.EXTRA_TITLE, sheetTitle)
                context.startActivity(Intent.createChooser(send, sheetTitle))
            })
        },
    ) {
        item(key = "header") {
            Column(
                verticalArrangement = Arrangement.spacedBy(GridUnit * 2),
                modifier = Modifier.fillMaxWidth().padding(start = PageMargin, end = PageMargin, bottom = GridUnit * 3),
            ) {
                val iconSize = GridUnit * 12
                val iconPx = with(LocalDensity.current) { iconSize.roundToPx() }
                // Always round, masked and shadowed the same way app icons are in the lens. Rendered larger by the
                // shadow's inset, so the circle is drawn at its own size rather than scaled up.
                val icon = remember(iconPx) {
                    val drawable = ContextCompat.getDrawable(context, R.mipmap.ic_launcher)!!
                    val bitmapPx = iconPx + 2 * IconRenderer.shadowInset(iconPx)
                    IconRenderer.renderShaped(drawable, bitmapPx, IconShape.CIRCLE, shadow = true).asImageBitmap()
                }
                AppIcon(icon, iconSize)
                Column {
                    Text(stringResource(R.string.app_name), color = colors.primary)
                    Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME), color = colors.secondary)
                }
                Text(stringResource(R.string.about_tagline), color = colors.primary)
                listOf(R.string.about_body, R.string.about_algorithm, R.string.about_credits).forEach {
                    Text(stringResource(it), color = colors.secondary)
                }
            }
        }
        val links = listOf(
            Triple(R.string.about_paper, R.drawable.ic_description) { uriHandler.openUri(PAPER_URL) },
            Triple(R.string.about_source, R.drawable.ic_code) { uriHandler.openUri(SOURCE_URL) },
            Triple(R.string.about_rate, R.drawable.ic_star) { uriHandler.openUri(PLAY_URL) },
            Triple(R.string.about_licenses, R.drawable.ic_gavel, onLicenses),
        )
        links.forEachIndexed { index, (title, icon, action) ->
            item(key = title) {
                NavigationItem(
                    title = stringResource(title),
                    leading = { Symbol(icon, contentDescription = null) },
                    trailing = if (index < links.lastIndex) {
                        { Symbol(R.drawable.ic_open_in_new, contentDescription = null) }
                    } else {
                        null
                    },
                    onClick = action,
                )
            }
        }
        if (debugPro != null) {
            item(key = "debug-pro") {
                SwitchItem(
                    title = stringResource(R.string.debug_pro),
                    summary = stringResource(R.string.debug_pro_summary),
                    checked = debugPro,
                    onCheckedChange = onDebugProChange,
                )
            }
        }
    }
}

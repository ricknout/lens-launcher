@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package nickrout.lenslauncher.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lens
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.ViewModule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nickrout.lenslauncher.R
import nickrout.lenslauncher.settings.components.NavigationItem
import nickrout.lenslauncher.settings.components.SettingsScaffold

@Composable
fun SettingsHomeScreen(
    isDefaultHome: Boolean,
    onSetDefaultHome: () -> Unit,
    onShowApps: () -> Unit,
    onNavigate: (Any) -> Unit,
) {
    SettingsScaffold(
        title = stringResource(R.string.settings_title),
        onBack = null,
        actions = {
            IconButton(onClick = onShowApps) {
                Icon(Icons.Rounded.ViewModule, contentDescription = stringResource(R.string.show_apps))
            }
        },
    ) {
        if (!isDefaultHome) {
            item(key = "default-home") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.set_default_title), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.set_default_body), style = MaterialTheme.typography.bodyMedium)
                        Button(onClick = onSetDefaultHome, modifier = Modifier.padding(top = 4.dp)) {
                            Text(stringResource(R.string.set_default_action))
                        }
                    }
                }
            }
        }
        val categories = listOf(
            Category(LensRoute, R.string.category_lens, R.string.category_lens_summary, Icons.Rounded.Lens),
            Category(AppsRoute, R.string.category_apps, R.string.category_apps_summary, Icons.Rounded.Apps),
            Category(
                AppearanceRoute,
                R.string.category_appearance,
                R.string.category_appearance_summary,
                Icons.Rounded.Palette,
            ),
            Category(
                FeedbackRoute,
                R.string.category_feedback,
                R.string.category_feedback_summary,
                Icons.Rounded.Vibration,
            ),
            Category(AboutRoute, R.string.category_about, R.string.category_about_summary, Icons.Rounded.Info),
        )
        categories.forEachIndexed { index, category ->
            item(key = category.title) {
                NavigationItem(
                    title = stringResource(category.title),
                    summary = stringResource(category.summary),
                    leading = { Icon(category.icon, contentDescription = null) },
                    index = index,
                    count = categories.size,
                    onClick = { onNavigate(category.route) },
                )
            }
        }
    }
}

private data class Category(val route: Any, val title: Int, val summary: Int, val icon: ImageVector)

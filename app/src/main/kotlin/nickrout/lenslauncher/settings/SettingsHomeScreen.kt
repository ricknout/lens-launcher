@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package nickrout.lenslauncher.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.settings.IconShape
import nickrout.lenslauncher.settings.components.NavigationItem
import nickrout.lenslauncher.settings.components.SettingsScaffold
import nickrout.lenslauncher.settings.components.toComposeShape

@Composable
fun SettingsHomeScreen(
    isDefaultHome: Boolean,
    onSetDefaultHome: () -> Unit,
    onShowApps: () -> Unit,
    onNavigate: (Any) -> Unit,
    iconShape: IconShape = IconShape.CIRCLE,
) {
    SettingsScaffold(
        title = stringResource(R.string.settings_title),
        onBack = null,
        actions = {
            IconButton(onClick = onShowApps) {
                Icon(Icons.Rounded.Apps, contentDescription = stringResource(R.string.show_apps))
            }
        },
    ) {
        if (!isDefaultHome) {
            item(key = "default-home") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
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
            Category(LensRoute, R.string.category_lens, R.string.category_lens_summary, icon = null),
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
                    leading = {
                        if (category.icon != null) {
                            Icon(category.icon, contentDescription = null)
                        } else {
                            ShapeIcon(iconShape)
                        }
                    },
                    index = index,
                    count = categories.size,
                    onClick = { onNavigate(category.route) },
                )
            }
        }
    }
}

/** The lens category's icon is drawn in the chosen icon shape. */
private data class Category(val route: Any, val title: Int, val summary: Int, val icon: ImageVector?)

/** [shape] filled like a 24dp Material icon, whose filled shapes sit inside a 2dp margin. */
@Composable
private fun ShapeIcon(shape: IconShape) {
    val composeShape = remember(shape) { shape.toComposeShape() }
    Box(Modifier.size(24.dp).padding(2.dp).background(LocalContentColor.current, composeShape))
}

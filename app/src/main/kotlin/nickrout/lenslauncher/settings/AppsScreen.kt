@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package nickrout.lenslauncher.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.apps.AppEntry
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.settings.SortType
import nickrout.lenslauncher.settings.components.SettingsScaffold
import nickrout.lenslauncher.settings.components.settingsItemColors
import nickrout.lenslauncher.settings.components.settingsItemShapes

val SortType.labelRes: Int
    get() = when (this) {
        SortType.LABEL_ASCENDING -> R.string.sort_label_ascending
        SortType.LABEL_DESCENDING -> R.string.sort_label_descending
        SortType.INSTALL_DATE_NEWEST_FIRST -> R.string.sort_install_newest
        SortType.INSTALL_DATE_OLDEST_FIRST -> R.string.sort_install_oldest
        SortType.ICON_HUE_ASCENDING -> R.string.sort_hue_ascending
        SortType.ICON_HUE_DESCENDING -> R.string.sort_hue_descending
        SortType.OPEN_COUNT_MOST_FIRST -> R.string.sort_open_most
        SortType.OPEN_COUNT_LEAST_FIRST -> R.string.sort_open_least
    }

@Composable
fun AppsScreen(
    state: AppsUiState,
    onQueryChange: (String) -> Unit,
    onVisibleChange: (AppKey, Boolean) -> Unit,
    onShowAll: () -> Unit,
    onSortTypeChange: (SortType) -> Unit,
    onAppInfo: (AppKey) -> Unit,
    onUninstall: (AppKey) -> Unit,
    onBack: () -> Unit,
) {
    SettingsScaffold(title = stringResource(R.string.category_apps), onBack = onBack) {
        item(key = "search") {
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChange,
                placeholder = { Text(stringResource(R.string.search_apps)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Clear, contentDescription = stringResource(R.string.cancel))
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item(key = "controls") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            ) {
                SortChip(state.sortType, onSortTypeChange)
                Spacer(Modifier.weight(1f))
                if (state.hiddenCount > 0) {
                    Text(
                        pluralStringResource(R.plurals.hidden_count, state.hiddenCount, state.hiddenCount),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = onShowAll) { Text(stringResource(R.string.show_all)) }
                }
            }
        }
        if (state.loading) {
            item(key = "loading") {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
            }
        }
        itemsIndexed(state.apps, key = { _, entry -> entry.app.key.id }) { index, entry ->
            AppRow(
                entry = entry,
                index = index,
                count = state.apps.size,
                onVisibleChange = { onVisibleChange(entry.app.key, it) },
                onAppInfo = { onAppInfo(entry.app.key) },
                onUninstall = { onUninstall(entry.app.key) },
            )
        }
    }
}

@Composable
private fun SortChip(sortType: SortType, onChange: (SortType) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        AssistChip(
            onClick = { expanded = true },
            label = { Text(stringResource(sortType.labelRes)) },
            leadingIcon = {
                Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = stringResource(R.string.sort_by))
            },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            SortType.entries.forEach { type ->
                DropdownMenuItem(
                    text = { Text(stringResource(type.labelRes)) },
                    leadingIcon = { RadioButton(selected = type == sortType, onClick = null) },
                    onClick = {
                        onChange(type)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun AppRow(
    entry: AppEntry,
    index: Int,
    count: Int,
    onVisibleChange: (Boolean) -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
) {
    val visible = !entry.hidden
    val visibleLabel = stringResource(R.string.app_visible)
    SegmentedListItem(
        checked = visible,
        onCheckedChange = onVisibleChange,
        shapes = settingsItemShapes(index, count),
        colors = settingsItemColors(),
        leadingContent = {
            Image(
                bitmap = remember(entry.app.icon) { entry.app.icon.asImageBitmap() },
                contentDescription = null,
                modifier = Modifier.size(40.dp),
            )
        },
        supportingContent = if (entry.app.isWorkProfile) {
            {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Work, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.size(4.dp))
                    Text(stringResource(R.string.work_profile))
                }
            }
        } else {
            null
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(
                    checked = visible,
                    onCheckedChange = null,
                    modifier = Modifier.semantics { contentDescription = visibleLabel },
                )
                AppMenu(onAppInfo, onUninstall)
            }
        },
        modifier = Modifier.fillMaxWidth(),
        content = { Text(entry.app.label) },
    )
}

@Composable
private fun AppMenu(onAppInfo: () -> Unit, onUninstall: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.more_options))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.app_info)) },
                onClick = {
                    expanded = false
                    onAppInfo()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.uninstall)) },
                onClick = {
                    expanded = false
                    onUninstall()
                },
            )
        }
    }
}

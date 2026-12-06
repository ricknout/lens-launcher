@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package nickrout.lenslauncher.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.apps.AppEntry
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.settings.SortType
import nickrout.lenslauncher.settings.components.GridUnit
import nickrout.lenslauncher.settings.components.LensSwitch
import nickrout.lenslauncher.settings.components.PageMargin
import nickrout.lenslauncher.settings.components.SettingsScaffold
import nickrout.lenslauncher.settings.components.StrokeWidth
import nickrout.lenslauncher.settings.components.Symbol
import nickrout.lenslauncher.settings.components.SymbolButton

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
    val colors = MaterialTheme.colorScheme
    SettingsScaffold(title = stringResource(R.string.category_apps), onBack = onBack) {
        item(key = "search") {
            SearchField(state.query, onQueryChange, Modifier.padding(horizontal = PageMargin))
        }
        item(key = "controls") {
            // When a long sort label leaves too little room, the hidden count moves to a line of its own rather than
            // wrapping onto two lines, which would make the row taller and shift the chip.
            FlowRow(
                itemVerticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(GridUnit),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = PageMargin, end = TrailingButtonInset, top = GridUnit * 2, bottom = GridUnit),
            ) {
                // As tall as the Show all button, so it appearing beside the chip doesn't shift the chip.
                Box(Modifier.heightIn(min = GridUnit * 6), contentAlignment = Alignment.CenterStart) {
                    SortChip(state.sortType, onSortTypeChange)
                }
                if (state.hiddenCount > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(GridUnit, Alignment.End),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            pluralStringResource(R.plurals.hidden_count, state.hiddenCount, state.hiddenCount),
                            color = colors.secondary,
                            softWrap = false,
                        )
                        TextButton(onClick = onShowAll) { Text(stringResource(R.string.show_all), softWrap = false) }
                    }
                }
            }
        }
        if (state.loading) {
            item(key = "loading") {
                Box(Modifier.fillMaxWidth().padding(GridUnit * 4), contentAlignment = Alignment.Center) {
                    LoadingIndicator(color = colors.primary)
                }
            }
        }
        items(state.apps, key = { entry -> entry.app.key.id }) { entry ->
            AppRow(
                entry = entry,
                onVisibleChange = { onVisibleChange(entry.app.key, it) },
                onAppInfo = { onAppInfo(entry.app.key) },
                onUninstall = { onUninstall(entry.app.key) },
            )
        }
    }
}

/** Puts a trailing button's text or icon on the page margin: 12dp plus the button's own 12dp padding. */
private val TrailingButtonInset = PageMargin - 12.dp

/** A search field drawn as a 2dp secondary pill outline, with no fill. */
@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodyLarge.copy(color = colors.primary)
    // The field owns its text and reports each change; nothing else sets the query, so none flows back down.
    val field = rememberTextFieldState(query)
    val currentOnQueryChange by rememberUpdatedState(onQueryChange)
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect { currentOnQueryChange(it) } }
    BasicTextField(
        state = field,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = style,
        cursorBrush = SolidColor(colors.primary),
        modifier = modifier.fillMaxWidth(),
        decorator = { innerField ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(GridUnit * 2),
                modifier = Modifier
                    .height(GridUnit * 7)
                    .border(StrokeWidth, colors.secondary, CircleShape)
                    .padding(start = GridUnit * 2, end = GridUnit),
            ) {
                Symbol(R.drawable.ic_search, contentDescription = null, tint = colors.secondary)
                Box(Modifier.weight(1f)) {
                    if (field.text.isEmpty()) {
                        Text(
                            stringResource(R.string.search_apps),
                            style = style,
                            color = colors.secondary,
                        )
                    }
                    innerField()
                }
                if (field.text.isNotEmpty()) {
                    CompositionLocalProvider(LocalContentColor provides colors.secondary) {
                        SymbolButton(R.drawable.ic_close, stringResource(R.string.cancel), { field.clearText() })
                    }
                }
            }
        },
    )
}

/** The sort order as an outlined pill chip, opening a menu of orders. */
@Composable
private fun SortChip(sortType: SortType, onChange: (SortType) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Box {
        // Spaced like the search field above: 16dp before the icon and 16dp between icon and label.
        Surface(
            onClick = { expanded = true },
            shape = CircleShape,
            color = colors.background,
            contentColor = colors.primary,
            border = BorderStroke(StrokeWidth, colors.secondary),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(GridUnit * 2),
                modifier = Modifier.height(GridUnit * 5).padding(start = GridUnit * 2, end = GridUnit * 3),
            ) {
                Symbol(R.drawable.ic_sort, contentDescription = stringResource(R.string.sort_by))
                Text(stringResource(sortType.labelRes))
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, containerColor = colors.background) {
            SortType.entries.forEach { type ->
                val selected = type == sortType
                DropdownMenuItem(
                    text = {
                        Text(stringResource(type.labelRes), color = if (selected) colors.primary else colors.secondary)
                    },
                    trailingIcon = if (selected) {
                        { Symbol(R.drawable.ic_check, contentDescription = null, tint = colors.primary) }
                    } else {
                        null
                    },
                    onClick = {
                        onChange(type)
                        expanded = false
                    },
                    modifier = Modifier.semantics { this.selected = selected },
                )
            }
        }
    }
}

@Composable
private fun AppRow(
    entry: AppEntry,
    onVisibleChange: (Boolean) -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
) {
    val visible = !entry.hidden
    val visibleLabel = stringResource(R.string.app_visible)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GridUnit * 2),
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = visible, role = Role.Switch, onValueChange = onVisibleChange)
            .heightIn(min = GridUnit * 9)
            .padding(start = PageMargin, end = TrailingButtonInset, top = GridUnit, bottom = GridUnit),
    ) {
        Image(
            bitmap = remember(entry.app.icon) { entry.app.icon.asImageBitmap() },
            contentDescription = null,
            modifier = Modifier.size(GridUnit * 5),
        )
        Column(Modifier.weight(1f)) {
            Text(entry.app.label, color = MaterialTheme.colorScheme.primary)
            if (entry.app.isWorkProfile) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(GridUnit),
                ) {
                    Symbol(R.drawable.ic_work, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Text(stringResource(R.string.work_profile), color = MaterialTheme.colorScheme.secondary)
                }
            }
        }
        LensSwitch(visible, Modifier.semantics { contentDescription = visibleLabel })
        AppMenu(onAppInfo, onUninstall)
    }
}

@Composable
private fun AppMenu(onAppInfo: () -> Unit, onUninstall: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Box {
        CompositionLocalProvider(LocalContentColor provides colors.secondary) {
            SymbolButton(R.drawable.ic_more_vert, stringResource(R.string.more_options), { expanded = true })
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, containerColor = colors.background) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.app_info), color = colors.primary) },
                onClick = {
                    expanded = false
                    onAppInfo()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.uninstall), color = colors.primary) },
                onClick = {
                    expanded = false
                    onUninstall()
                },
            )
        }
    }
}

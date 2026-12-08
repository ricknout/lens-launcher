package nickrout.lenslauncher.settings.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.iconpack.IconPackInfo

/**
 * Chooses an icon pack, or the system icons, from a bottom sheet in the settings style: the background color, the
 * title in the title style, and rows on the sheet with no containers of their own. Rows show each pack's icon at
 * the Apps list's size, with a check beside the selected one.
 *
 * [packs] is null while they load.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IconPackSheet(
    packs: List<IconPackInfo>?,
    selected: String?,
    onSelect: (String?) -> Unit,
    onGetMore: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    fun close(then: () -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            then()
            onDismiss()
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = MaxContentWidth,
        containerColor = colors.background,
        contentColor = colors.primary,
        tonalElevation = 0.dp,
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.secondary) },
    ) {
        IconPackList(
            packs = packs,
            selected = selected,
            onSelect = { pack -> close { onSelect(pack) } },
            onGetMore = { close(onGetMore) },
        )
    }
}

/** The sheet's content, apart so it can be shown and tested without a window of its own. */
@Composable
fun IconPackList(
    packs: List<IconPackInfo>?,
    selected: String?,
    onSelect: (String?) -> Unit,
    onGetMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    // A pack that has been uninstalled leaves the system icons showing, so that's what reads as selected.
    val effective = selected?.takeIf { packs == null || packs.any { it.packageName == selected } }
    LazyColumn(modifier.selectableGroup(), contentPadding = PaddingValues(bottom = GridUnit * 2)) {
        item(key = "title") {
            Text(
                stringResource(R.string.setting_icon_pack),
                style = MaterialTheme.typography.headlineLarge,
                color = colors.primary,
                modifier = Modifier.padding(start = PageMargin, end = PageMargin, bottom = GridUnit * 3),
            )
        }
        item(key = "system") {
            PackRow(
                title = stringResource(R.string.icon_pack_system),
                selected = effective == null,
                onClick = { onSelect(null) },
                leading = { Symbol(R.drawable.ic_apps, contentDescription = null, tint = colors.primary) },
            )
        }
        if (packs != null) {
            items(packs, key = { it.packageName }) { pack ->
                PackRow(
                    title = pack.label,
                    selected = effective == pack.packageName,
                    onClick = { onSelect(pack.packageName) },
                    leading = { AppIcon(remember(pack.icon) { pack.icon.asImageBitmap() }, PackIconSize) },
                )
            }
            item(key = "get-more") {
                PackRow(
                    title = stringResource(R.string.icon_pack_get),
                    summary = stringResource(
                        if (packs.isEmpty()) R.string.icon_pack_none else R.string.icon_pack_get_summary,
                    ),
                    onClick = onGetMore,
                    leading = { Symbol(R.drawable.ic_add, contentDescription = null, tint = colors.primary) },
                    trailing = {
                        Symbol(R.drawable.ic_open_in_new, contentDescription = null, tint = colors.secondary)
                    },
                )
            }
        }
    }
}

/** Matches the Apps list's icons, so a pack's icon looks as it does there. */
private val PackIconSize = GridUnit * 5

/**
 * A row on the sheet: a [PackIconSize] slot for [leading] (a pack's icon, or a symbol centered in the same space so
 * every title lines up), the title over an optional summary, and a check when [selected].
 */
@Composable
private fun PackRow(
    title: String,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
    summary: String? = null,
    selected: Boolean? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = if (selected != null) {
        Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
    } else {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GridUnit * 2),
        modifier = Modifier
            .fillMaxWidth()
            .then(interaction)
            .heightIn(min = GridUnit * 9)
            .padding(horizontal = PageMargin, vertical = GridUnit),
    ) {
        Box(Modifier.size(PackIconSize), contentAlignment = Alignment.Center) { leading() }
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.primary)
            if (summary != null) Text(summary, color = colors.secondary)
        }
        if (selected == true) Symbol(R.drawable.ic_check, contentDescription = null, tint = colors.primary)
        trailing?.invoke()
    }
}

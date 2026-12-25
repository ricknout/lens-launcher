package nickrout.lenslauncher.apps

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.launch
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.apps.AppRepository
import nickrout.lenslauncher.data.apps.Folder
import nickrout.lenslauncher.settings.components.GridUnit
import nickrout.lenslauncher.settings.components.LensBottomSheet
import nickrout.lenslauncher.settings.components.NameField
import nickrout.lenslauncher.settings.components.PageMargin
import nickrout.lenslauncher.settings.components.SettingRow
import nickrout.lenslauncher.settings.components.Symbol
import nickrout.lenslauncher.settings.components.sheetContentPadding

/**
 * Moves an app into one of [folders], out of any folder, or into a new folder named in the same sheet. [current] is
 * the folder it's in now, or null.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveToFolderSheet(
    folders: List<Folder>,
    current: Long?,
    onMove: (Long?) -> Unit,
    onMoveToNew: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState =
        rememberBottomSheetState(SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } }
    LensBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        MoveToFolderContent(
            folders,
            current,
            onMove = { onMove(it).also { close() } },
            onMoveToNew = { onMoveToNew(it).also { close() } },
            onCancel = close,
        )
    }
}

/**
 * [MoveToFolderSheet]'s content, apart so it can be shown and tested without a window of its own: the folders to
 * choose from, then New folder, which names one in place of the list.
 */
@Composable
fun MoveToFolderContent(
    folders: List<Folder>,
    current: Long?,
    onMove: (Long?) -> Unit,
    onMoveToNew: (String) -> Unit,
    onCancel: () -> Unit,
) {
    var naming by rememberSaveable { mutableStateOf(false) }
    if (naming) {
        FolderNameContent(
            title = stringResource(R.string.new_folder),
            initial = "",
            onSave = onMoveToNew,
            onCancel = onCancel,
            modifier = Modifier.padding(sheetContentPadding()),
        )
        return
    }
    val colors = MaterialTheme.colorScheme
    LazyColumn(contentPadding = sheetContentPadding(bottom = GridUnit * 2)) {
        item(key = "title") {
            Text(
                stringResource(R.string.move_to_folder),
                style = MaterialTheme.typography.headlineLarge,
                color = colors.primary,
                modifier = Modifier
                    .padding(start = PageMargin, end = PageMargin, bottom = GridUnit)
                    .semantics { heading() },
            )
        }
        items(folders, key = { it.id }) { folder ->
            FolderChoice(R.drawable.ic_folder, folder.name, folder.id == current) { onMove(folder.id) }
        }
        item(key = "none") {
            FolderChoice(R.drawable.ic_folder_off, stringResource(R.string.no_folder), current == null) {
                onMove(null)
            }
        }
        item(key = "new") {
            FolderChoice(R.drawable.ic_create_new_folder, stringResource(R.string.new_folder), false) {
                naming = true
            }
        }
    }
}

/** One choice in [MoveToFolderContent]: a folder, with a check on the one the app is in. */
@Composable
private fun FolderChoice(symbol: Int, label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    SettingRow(
        title = label,
        leading = { Symbol(symbol, contentDescription = null, tint = colors.primary) },
        trailing = if (selected) {
            { Symbol(R.drawable.ic_check, contentDescription = null, tint = colors.primary) }
        } else {
            null
        },
        modifier = Modifier
            .semantics { this.selected = selected }
            .clickable(onClick = onClick),
    )
}

/** Names a new folder, or renames one, in a bottom sheet: [title] over its name, starting as [initial]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderNameSheet(title: String, initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val sheetState =
        rememberBottomSheetState(SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } }
    LensBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        FolderNameContent(
            title,
            initial,
            onSave = { onSave(it).also { close() } },
            onCancel = close,
            modifier = Modifier.padding(sheetContentPadding()),
        )
    }
}

/** A folder's name to type, laid out as the Customize sheet's name is, saved only when it isn't blank. */
@Composable
fun FolderNameContent(
    title: String,
    initial: String,
    onSave: (String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val name = rememberTextFieldState(initial)
    Column(
        verticalArrangement = Arrangement.spacedBy(GridUnit * 3),
        modifier = modifier.fillMaxWidth().padding(start = PageMargin, end = PageMargin, bottom = GridUnit * 3),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.headlineLarge,
            color = colors.primary,
            modifier = Modifier.semantics { heading() },
        )
        Column(verticalArrangement = Arrangement.spacedBy(GridUnit)) {
            NameField(
                name,
                placeholder = stringResource(R.string.folder_name),
                label = stringResource(R.string.folder_name),
            )
            Text(
                stringResource(R.string.name_count, name.text.length, AppRepository.MAX_LABEL_LENGTH),
                color = colors.secondary,
                modifier = Modifier.align(Alignment.End).padding(end = GridUnit * 2),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GridUnit)) {
            Button(
                onClick = { onSave(name.text.toString()) },
                enabled = name.text.isNotBlank(),
                modifier = Modifier.heightIn(min = GridUnit * 6),
            ) { Text(stringResource(R.string.save)) }
            TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
        }
    }
}

/** Asks before deleting the folder [name]: its apps stay, outside any folder. */
@Composable
fun DeleteFolderDialog(name: String, onDelete: () -> Unit, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.background,
        titleContentColor = colors.primary,
        textContentColor = colors.secondary,
        title = { Text(stringResource(R.string.delete_folder_title, name)) },
        text = { Text(stringResource(R.string.delete_folder_message)) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                onDelete()
            }) { Text(stringResource(R.string.delete)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

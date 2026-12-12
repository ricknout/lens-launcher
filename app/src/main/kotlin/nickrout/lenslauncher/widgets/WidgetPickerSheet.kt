package nickrout.lenslauncher.widgets

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import nickrout.lenslauncher.R
import nickrout.lenslauncher.settings.components.GridUnit
import nickrout.lenslauncher.settings.components.MaxContentWidth
import nickrout.lenslauncher.settings.components.PageMargin

/** The size of each widget's preview in the picker. */
val WidgetPreviewSize = GridUnit * 12

/**
 * Chooses a widget to add, from a bottom sheet in the settings style: the title, then each app's name over its
 * widgets, each with its preview, name and, on Android 12+, description. [choices] is null while they load.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetPickerSheet(choices: List<WidgetChoice>?, onPick: (WidgetChoice) -> Unit, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = MaxContentWidth,
        containerColor = colors.background,
        contentColor = colors.primary,
        tonalElevation = 0.dp,
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.secondary) },
    ) {
        WidgetPickerList(choices, onPick = { choice ->
            scope.launch { sheetState.hide() }.invokeOnCompletion {
                onDismiss()
                onPick(choice)
            }
        })
    }
}

/** The sheet's content, apart so it can be shown and tested without a window of its own. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WidgetPickerList(choices: List<WidgetChoice>?, onPick: (WidgetChoice) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    LazyColumn(modifier, contentPadding = PaddingValues(bottom = GridUnit * 2)) {
        item(key = "title") {
            Text(
                stringResource(R.string.widgets_title),
                style = MaterialTheme.typography.headlineLarge,
                color = colors.primary,
                modifier = Modifier.padding(start = PageMargin, end = PageMargin, bottom = GridUnit * 2),
            )
        }
        if (choices == null) {
            item(key = "loading") {
                Box(Modifier.fillMaxWidth().padding(GridUnit * 4), contentAlignment = Alignment.Center) {
                    LoadingIndicator()
                }
            }
            return@LazyColumn
        }
        // The same widget can appear once per profile, so each is keyed by its place in the list.
        choices.withIndex().groupBy { it.value.appLabel }.forEach { (app, widgets) ->
            item(key = "app-$app") {
                Text(
                    app,
                    color = colors.secondary,
                    modifier = Modifier.padding(
                        start = PageMargin,
                        end = PageMargin,
                        top = GridUnit * 3,
                        bottom = GridUnit,
                    ),
                )
            }
            items(widgets, key = { "widget-${it.index}" }) { (_, choice) ->
                WidgetChoiceRow(choice, onClick = { onPick(choice) })
            }
        }
    }
}

@Composable
private fun WidgetChoiceRow(choice: WidgetChoice, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = PageMargin, vertical = GridUnit * 2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GridUnit * 2),
    ) {
        Box(Modifier.size(WidgetPreviewSize), contentAlignment = Alignment.Center) {
            choice.preview?.let { preview ->
                Image(
                    remember(preview) { preview.asImageBitmap() },
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(WidgetPreviewSize),
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(choice.label, color = colors.primary)
            choice.description?.takeIf { it.isNotBlank() }?.let { Text(it, color = colors.secondary) }
        }
    }
}

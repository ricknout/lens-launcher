package nickrout.lenslauncher.settings.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.apps.AppEntry
import nickrout.lenslauncher.data.apps.AppRepository
import nickrout.lenslauncher.data.apps.IconChange

/**
 * Renames an app and gives it an icon from an image, in a bottom sheet. Nothing changes until Save; a blank name
 * means the app's own.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppCustomizeSheet(
    entry: AppEntry,
    onSave: suspend (label: String?, icon: IconChange) -> Boolean,
    previewIcon: suspend (Uri, sizePx: Int) -> Bitmap?,
    onDismiss: () -> Unit,
) {
    val sheetState =
        rememberBottomSheetState(SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } }
    LensBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        AppCustomizeContent(entry, onSave, previewIcon, onDone = close, Modifier.padding(sheetContentPadding()))
    }
}

/** The sheet's content, apart so it can be shown and tested without a window of its own. */
@Composable
fun AppCustomizeContent(
    entry: AppEntry,
    onSave: suspend (label: String?, icon: IconChange) -> Boolean,
    previewIcon: suspend (Uri, sizePx: Int) -> Bitmap?,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val name = rememberTextFieldState(entry.customLabel.orEmpty())
    var chosen by rememberSaveable { mutableStateOf<Uri?>(null) }
    var reset by rememberSaveable { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            chosen = uri
            reset = false
            failed = false
        }
    }
    val sizePx = entry.originalIcon.width
    val chosenPreview by produceState<Bitmap?>(null, chosen) { value = chosen?.let { previewIcon(it, sizePx) } }
    val icon = when {
        chosen != null -> chosenPreview
        reset -> entry.originalIcon
        entry.customIcon -> entry.app.icon
        else -> entry.originalIcon
    }
    val custom = chosen != null || (entry.customIcon && !reset)
    Column(
        verticalArrangement = Arrangement.spacedBy(GridUnit * 3),
        modifier = modifier.fillMaxWidth().padding(start = PageMargin, end = PageMargin, bottom = GridUnit * 3),
    ) {
        Text(
            stringResource(R.string.customize),
            style = MaterialTheme.typography.headlineLarge,
            color = colors.primary,
            modifier = Modifier.semantics { heading() },
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GridUnit * 3),
        ) {
            Box(Modifier.heightIn(min = IconPreviewSize)) {
                icon?.let { AppIcon(remember(it) { it.asImageBitmap() }, IconPreviewSize) }
            }
            // The text buttons' own padding is taken out of the gap, so their labels line up with each other.
            Column(Modifier.offset(x = -TextButtonInset)) {
                TextButton(onClick = {
                    pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { Text(stringResource(R.string.choose_image)) }
                if (custom) {
                    TextButton(onClick = {
                        chosen = null
                        reset = true
                        failed = false
                    }) { Text(stringResource(R.string.use_app_icon)) }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(GridUnit)) {
            NameField(name, placeholder = entry.originalLabel)
            Text(
                stringResource(R.string.name_count, name.text.length, AppRepository.MAX_LABEL_LENGTH),
                color = colors.secondary,
                modifier = Modifier.align(Alignment.End).padding(end = GridUnit * 2),
            )
        }
        if (failed) Text(stringResource(R.string.image_failed), color = colors.secondary)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GridUnit)) {
            Button(
                onClick = {
                    val change = when {
                        chosen != null -> IconChange.Set(chosen!!)
                        reset -> IconChange.Reset
                        else -> IconChange.Keep
                    }
                    scope.launch {
                        if (onSave(name.text.toString(), change)) onDone() else failed = true
                    }
                },
                modifier = Modifier.heightIn(min = GridUnit * 6),
            ) { Text(stringResource(R.string.save)) }
            TextButton(onClick = onDone) { Text(stringResource(R.string.cancel)) }
        }
    }
}

/**
 * A name as a 2dp secondary pill outline, like the Apps search field, showing [placeholder] when blank: an app's own
 * name, or what to type. A screen reader calls it [label].
 */
@Composable
fun NameField(
    state: TextFieldState,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.customize_name),
) {
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodyLarge.copy(color = colors.primary)
    BasicTextField(
        state = state,
        // Cuts what's typed or pasted at the limit, where maxLength would refuse a long paste outright.
        inputTransformation = {
            if (length > AppRepository.MAX_LABEL_LENGTH) replace(AppRepository.MAX_LABEL_LENGTH, length, "")
        },
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = style,
        cursorBrush = SolidColor(colors.primary),
        modifier = modifier.fillMaxWidth().semantics { contentDescription = label },
        decorator = { innerField ->
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .height(GridUnit * 7)
                    .border(StrokeWidth, colors.secondary, CircleShape)
                    .padding(horizontal = GridUnit * 3),
            ) {
                if (state.text.isEmpty()) Text(placeholder, style = style, color = colors.secondary)
                innerField()
            }
        },
    )
}

/** Large enough to judge a photo as an icon. */
private val IconPreviewSize = GridUnit * 12

/** [androidx.compose.material3.ButtonDefaults.TextButtonContentPadding]'s horizontal padding. */
private val TextButtonInset = GridUnit * 1.5f

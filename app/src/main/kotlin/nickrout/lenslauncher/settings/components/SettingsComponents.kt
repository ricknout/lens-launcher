@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package nickrout.lenslauncher.settings.components

import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import nickrout.lenslauncher.R

/** A settings page: large flexible top app bar over a lazy list. */
@Composable
fun SettingsScaffold(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    content: LazyListScope.() -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val listState = rememberLazyListState()
    val overscroll = rememberOverscrollEffect()
    val stretchWhenFits = remember(listState, overscroll) { StretchWhenContentFits(listState, overscroll) }
    Scaffold(
        // Outermost, so the top app bar collapses and expands before any leftover drag becomes a stretch.
        modifier = modifier
            .nestedScroll(stretchWhenFits)
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.navigate_back))
                        }
                    }
                },
                actions = { actions() },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            overscrollEffect = overscroll,
            // Fill the page so drags below short content still reach the list and stretch it.
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            content = content,
        )
    }
}

/**
 * Native Android lists stretch on overscroll even when their content fits, but Compose only stretches a list that
 * can scroll. While the list has nowhere to scroll, this starts the list's own overscroll stretch from drag left
 * over after the top app bar. Once a stretch is in progress the list dispatches overscroll itself (growing,
 * relaxing and releasing it), so this steps aside rather than feeding the same effect twice.
 */
private class StretchWhenContentFits(private val listState: LazyListState, private val overscroll: OverscrollEffect?) :
    NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        val effect = overscroll ?: return Offset.Zero
        val fits = !listState.canScrollForward && !listState.canScrollBackward
        val idle = !effect.isInProgress
        if (!fits || !idle || source != NestedScrollSource.UserInput || available == Offset.Zero) return Offset.Zero
        effect.applyToScroll(available, source) { Offset.Zero }
        return available
    }
}

/**
 * Colours for grouped settings rows: every row sits on the same container, so a toggle's checked state is
 * shown by its switch rather than by recolouring the whole row.
 */
@Composable
fun settingsItemColors(): ListItemColors {
    val colors = MaterialTheme.colorScheme
    return ListItemDefaults.segmentedColors(
        containerColor = colors.surfaceContainer,
        selectedContainerColor = colors.surfaceContainer,
        disabledContainerColor = colors.surfaceContainer,
        selectedContentColor = colors.onSurface,
        selectedLeadingContentColor = colors.onSurfaceVariant,
        selectedTrailingContentColor = colors.onSurfaceVariant,
        selectedSupportingContentColor = colors.onSurfaceVariant,
    )
}

/** Segmented shapes for row [index] of [count], without the selected-state shape morph. */
@Composable
fun settingsItemShapes(index: Int, count: Int): ListItemShapes =
    ListItemDefaults.segmentedShapes(index, count).let { it.copy(selectedShape = it.shape) }

/** A heading above a group of segmented items. */
fun LazyListScope.groupHeader(title: String) {
    item(key = "header-$title") {
        Text(
            title,
            style = MaterialTheme.typography.titleSmallEmphasized,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 8.dp),
        )
    }
}

/** A tappable row that navigates or opens a dialog. [index]/[count] give its position within its group. */
@Composable
fun NavigationItem(
    title: String,
    index: Int,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
) {
    SegmentedListItem(
        onClick = onClick,
        shapes = settingsItemShapes(index, count),
        colors = settingsItemColors(),
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        leadingContent = leading,
        trailingContent = trailing,
        supportingContent = summary?.let { { Text(it) } },
        content = { Text(title) },
    )
}

@Composable
fun SwitchItem(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    summary: String? = null,
    leading: (@Composable () -> Unit)? = null,
) {
    SegmentedListItem(
        checked = checked,
        onCheckedChange = onCheckedChange,
        shapes = settingsItemShapes(index, count),
        colors = settingsItemColors(),
        modifier = modifier.fillMaxWidth(),
        leadingContent = leading,
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        supportingContent = summary?.let { { Text(it) } },
        content = { Text(title) },
    )
}

/** A slider row whose value snaps to [step] increments within [range]. */
@Composable
fun SliderItem(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    valueLabel: @Composable (Float) -> String,
    onValueChangeFinished: (Float) -> Unit,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    onValueChange: (Float) -> Unit = {},
) {
    // Track the drag locally and persist on release, so DataStore isn't written on every frame.
    val steps = (((range.endInclusive - range.start) / step).toInt() - 1).coerceAtLeast(0)
    val state = rememberSliderState(value, steps, range)
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(value) { if (!dragging) state.value = value }
    SegmentedListItem(
        shapes = settingsItemShapes(index, count),
        colors = settingsItemColors(),
        modifier = modifier.fillMaxWidth(),
        trailingContent = { ValuePill(valueLabel(state.value)) },
        supportingContent = {
            Slider(
                state = state,
                onValueChange = {
                    dragging = true
                    state.value = it
                    onValueChange(it)
                },
                onValueChangeFinished = {
                    dragging = false
                    onValueChangeFinished(state.value)
                },
                colors = settingsSliderColors(),
                modifier = Modifier.semantics { contentDescription = title },
            )
        },
        content = { Text(title) },
    )
}

/**
 * The default inactive track (secondaryContainer) almost vanishes against a settings row's surfaceContainer
 * (about 1.1:1). Primary at the standard 38% muted alpha stays visible against the row and distinct from the
 * active track in any scheme, since primary is designed to contrast with surfaces. Stop indicators take the
 * colour that shows on each part of the track.
 */
@Composable
private fun settingsSliderColors(): SliderColors {
    val colors = MaterialTheme.colorScheme
    return SliderDefaults.colors(
        thumbColor = colors.primary,
        activeTrackColor = colors.primary,
        inactiveTrackColor = colors.primary.copy(alpha = 0.38f),
        activeTickColor = colors.onPrimary,
        inactiveTickColor = colors.primary,
    )
}

/** A slider's current value, in a tonal pill. */
@Composable
private fun ValuePill(text: String) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
        Text(
            text,
            style = MaterialTheme.typography.labelLargeEmphasized,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

/**
 * A leading icon on a tonal [shape], like the coloured icons in Pixel's Settings.
 */
@Composable
fun ShapeBadge(
    shape: Shape,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(40.dp).background(containerColor, shape),
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor, content = content)
    }
}

/** A row with a connected button group for choosing one of a few options. */
@Composable
fun <T> ChoiceItem(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
) {
    SegmentedListItem(
        shapes = settingsItemShapes(index, count),
        colors = settingsItemColors(),
        modifier = modifier.fillMaxWidth(),
        supportingContent = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                modifier = Modifier.padding(top = 8.dp).fillMaxWidth(),
            ) {
                options.forEachIndexed { i, (value, label) ->
                    ToggleButton(
                        checked = value == selected,
                        onCheckedChange = { onSelect(value) },
                        shapes = when (i) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }
        },
        content = { Text(title) },
    )
}

/** A filled circle showing a colour, used as a trailing swatch. */
@Composable
fun ColorSwatch(color: Color, modifier: Modifier = Modifier, size: Int = 28) {
    Box(
        modifier
            .size(size.dp)
            .background(color, CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
    )
}

val SwatchColors: List<Color> = listOf(
    0xFFF50057, 0xFFE53935, 0xFFD81B60, 0xFF8E24AA, 0xFF5E35B1, 0xFF3949AB,
    0xFF1E88E5, 0xFF039BE5, 0xFF00ACC1, 0xFF00897B, 0xFF43A047, 0xFF7CB342,
    0xFFC0CA33, 0xFFFDD835, 0xFFFFB300, 0xFFFB8C00, 0xFFF4511E, 0xFF6D4C41,
    0xFF757575, 0xFF546E7A, 0xFF263238, 0xFF000000, 0xFFF8BBD0, 0xFFFFFFFF,
).map { Color(it) }

/**
 * Picks a colour from a swatch grid or a custom hue, or "match theme" (null).
 * [onConfirm] receives an ARGB int or null.
 */
@Composable
fun ColorPickerDialog(
    title: String,
    initial: Int?,
    themeColor: Color,
    onConfirm: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    var selection by remember { mutableStateOf(initial?.let(::Color)) }
    var hue by remember {
        mutableFloatStateOf(
            initial?.let {
                val hsv = FloatArray(3)
                android.graphics.Color.colorToHSV(it, hsv)
                hsv[0]
            } ?: 0f,
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        confirmButton = {
            TextButton(onClick = { onConfirm(selection?.toArgb()) }) { Text(stringResource(R.string.done)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.RadioButton) { selection = null }
                        .padding(vertical = 4.dp),
                ) {
                    SelectableSwatch(themeColor, selected = selection == null, description = null) { selection = null }
                    Spacer(Modifier.size(12.dp))
                    Text(stringResource(R.string.color_match_theme))
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SwatchColors.forEach { color ->
                        SelectableSwatch(color, selected = selection == color, description = colorName(color)) {
                            selection = color
                        }
                    }
                }
                Text(stringResource(R.string.color_custom), style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val custom = Color.hsv(hue, 0.85f, 0.95f)
                    SelectableSwatch(custom, selected = selection == custom, description = null) { selection = custom }
                    Spacer(Modifier.size(12.dp))
                    val hueLabel = stringResource(R.string.color_hue)
                    val hueState = rememberSliderState(hue, 0, 0f..359f)
                    Slider(
                        state = hueState,
                        onValueChange = {
                            hueState.value = it
                            hue = it
                            selection = Color.hsv(it, 0.85f, 0.95f)
                        },
                        modifier = Modifier.height(40.dp).semantics { contentDescription = hueLabel },
                    )
                }
            }
        },
    )
}

@Composable
private fun SelectableSwatch(color: Color, selected: Boolean, description: String?, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(36.dp)
            .background(color, CircleShape)
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = CircleShape,
            )
            .semantics {
                this.selected = selected
                description?.let { contentDescription = it }
            }
            .clickable(role = Role.RadioButton, onClick = onClick),
    ) {
        if (selected) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = if (color.luminance() > 0.5f) Color.Black else Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private fun colorName(color: Color): String = "#%06X".format(color.toArgb() and 0xFFFFFF)

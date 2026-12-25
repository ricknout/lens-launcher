@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package nickrout.lenslauncher.settings.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.abs
import kotlin.math.roundToInt
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.apps.IconRenderer
import nickrout.lenslauncher.theme.isLensThemeDark

/*
 * The layout grid. Everything sits on multiples of 8dp: a 24dp page margin, 24dp icons with a 16dp gap to their
 * text, 16dp above and below each row (so rows are 64 or 80dp tall with the 24sp body line), and 40dp before each
 * group. Strokes are always 2dp.
 */

/** The base unit of the layout grid. */
val GridUnit = 8.dp

/** Horizontal page margin; text, icons and controls all start and end on it. */
val PageMargin = 24.dp

/** The space below a search field, before its results: the same on home and wherever search is pinned. */
val SearchFieldBottomPadding = GridUnit * 2

/** The only stroke width. */
val StrokeWidth = 2.dp

/** The widest a settings page's content gets, margins included; a wider window centers it. */
val MaxContentWidth = GridUnit * 80

/** Horizontal padding on each side that centers content no wider than [MaxContentWidth] in the window. */
@Composable
fun contentCenteringInset(): Dp {
    val windowWidth = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    return ((windowWidth - MaxContentWidth) / 2).coerceAtLeast(0.dp)
}

private val RowPadding = 16.dp
val IconSize = 24.dp

/** The corners of every menu: the Apps screen's, its sort menu and the lens's. Menus are the one rounded rectangle. */
val MenuShape = RoundedCornerShape(GridUnit * 3)

/**
 * How far menus rise above the page: Material's own elevation for menus. Their shadow is what sets them apart in the
 * light theme. Besides app icons, menus are the only thing in settings with a shadow.
 */
val MenuElevation = 3.dp

/** In the dark theme a menu's fill moves this far from the background toward primary, as a shadow doesn't show there. */
private const val DARK_MENU_TONE = 0.08f

/**
 * A menu's fill: the page's own background in the light theme, where the menu's shadow sets it apart, and a shade
 * toward primary in the dark theme, where a shadow can't be seen against the background.
 */
@Composable
fun menuColor(): Color {
    val colors = MaterialTheme.colorScheme
    return if (isLensThemeDark) lerp(colors.background, colors.primary, DARK_MENU_TONE) else colors.background
}

/** Every menu, unoutlined: [menuColor] and [MenuElevation]'s shadow set it apart from the page beneath. */
@Composable
fun LensDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    offset: DpOffset = DpOffset.Zero,
    content: @Composable ColumnScope.() -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        offset = offset,
        shape = MenuShape,
        containerColor = menuColor(),
        shadowElevation = MenuElevation,
        content = content,
    )
}
private val IconGap = 16.dp

/** A Material Symbol (Outlined, weight 400) from res/drawable, tinted with the current content color. */
@Composable
fun Symbol(
    @DrawableRes id: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    Icon(painterResource(id), contentDescription, modifier.size(IconSize), tint)
}

/** An icon button whose icon sits on the page margin when placed at the edge of the top bar. */
@Composable
fun SymbolButton(
    @DrawableRes id: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    IconButton(onClick = onClick, modifier = modifier, enabled = enabled) { Symbol(id, contentDescription) }
}

/**
 * A page's reset action for its top bar: the reset symbol, which asks first, in a dialog saying what it resets
 * ([message]), and resets with [onReset] once confirmed. It's disabled while the page is already at its defaults
 * ([enabled] false), as there's nothing to reset.
 */
@Composable
fun ResetDefaultsButton(message: String, enabled: Boolean, onReset: () -> Unit) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    SymbolButton(
        R.drawable.ic_reset_settings,
        stringResource(R.string.reset_defaults),
        { confirming = true },
        enabled = enabled,
    )
    if (confirming) {
        val colors = MaterialTheme.colorScheme
        AlertDialog(
            onDismissRequest = { confirming = false },
            containerColor = colors.background,
            titleContentColor = colors.primary,
            textContentColor = colors.secondary,
            title = { Text(stringResource(R.string.reset_confirm_title)) },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = {
                    confirming = false
                    onReset()
                }) { Text(stringResource(R.string.reset)) }
            },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/**
 * A settings page: a bare top bar over a lazy list that opens with the page's [title] in the title style. The
 * title reappears in the bar, in the body style, once it has scrolled away.
 */
@Composable
fun SettingsScaffold(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    listState: LazyListState = rememberLazyListState(),
    /**
     * Drawn behind the whole page, under the bars too. The top bar is then see-through, and the list is clipped
     * below it rather than scrolling under it.
     */
    backdrop: (@Composable () -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    val overscroll = rememberOverscrollEffect()
    val stretchWhenFits = remember(listState, overscroll) { StretchWhenContentFits(listState, overscroll) }
    val titleScrolledAway by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    val colors = MaterialTheme.colorScheme
    val inset = contentCenteringInset()
    Scaffold(
        modifier = modifier.nestedScroll(stretchWhenFits),
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            LensTopBar(
                title,
                titleScrolledAway,
                onBack,
                contentInset = inset,
                actions = actions,
                seeThrough = backdrop != null,
            )
        },
    ) { padding ->
        backdrop?.invoke()
        val barHeight = if (backdrop != null) padding.calculateTopPadding() else 0.dp
        LazyColumn(
            state = listState,
            overscrollEffect = overscroll,
            // Fill the page so drags below short content, or beside it on a wide window, still reach the list.
            modifier = Modifier.fillMaxSize().padding(top = barHeight).clipToBounds(),
            contentPadding = padding.centered(
                inset,
                bottomExtra = GridUnit * 5,
                top =
                    padding.calculateTopPadding() - barHeight,
            ),
        ) {
            item(key = "page-title") {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.primary,
                    modifier = Modifier.semantics { heading() }.padding(
                        start = PageMargin,
                        end = PageMargin,
                        top = GridUnit * 2,
                        bottom =
                            GridUnit * 3,
                    ),
                )
            }
            content()
        }
    }
}

/**
 * An app icon rendered with its shadow ([IconRenderer.renderShaped] with `shadow = true`), sized so the shape fills
 * [size] and sits on the layout edges while the shadow spills outside, the way a flat icon would.
 */
@Composable
fun AppIcon(bitmap: ImageBitmap, size: Dp, modifier: Modifier = Modifier) {
    Image(
        bitmap = bitmap,
        contentDescription = null,
        modifier = modifier.layout { measurable, _ ->
            val sizePx = size.roundToPx()
            val shape = bitmap.width - 2 * IconRenderer.shadowInset(bitmap.width)
            val drawnPx = (bitmap.width.toFloat() * sizePx / shape).roundToInt()
            val placeable = measurable.measure(Constraints.fixed(drawnPx, drawnPx))
            val spill = (drawnPx - sizePx) / 2
            layout(sizePx, sizePx) { placeable.place(-spill, -spill) }
        },
    )
}

/**
 * Content padding for a page list: the scaffold's [padding] top and bottom (plus [bottomExtra]), and on each side
 * the larger of its side padding and the centering [inset]. [top] replaces the top, as for a list placed below the bar.
 */
@Composable
fun PaddingValues.centered(inset: Dp, bottomExtra: Dp = 0.dp, top: Dp = calculateTopPadding()): PaddingValues {
    val direction = LocalLayoutDirection.current
    return PaddingValues(
        start = maxOf(calculateStartPadding(direction), inset),
        top = top,
        end = maxOf(calculateEndPadding(direction), inset),
        bottom = calculateBottomPadding() + bottomExtra,
    )
}

/**
 * The top bar: background color, no title until [showTitle], and its edge icons inset onto the page margin
 * (the bar's own 4dp inset plus a 48dp button's 12dp padding, plus 8dp).
 */
@Composable
fun LensTopBar(
    title: String,
    showTitle: Boolean,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    contentInset: Dp = 0.dp,
    actions: @Composable RowScope.() -> Unit = {},
    /** No background, to show what's behind the page. */
    seeThrough: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val container = if (seeThrough) Color.Transparent else colors.background
    // Each side takes the larger of the bar's own inset (a cutout or side navigation bar) and the content's
    // centering inset, as the page list does, so the edge icons stay on the content's margins.
    val direction = LocalLayoutDirection.current
    val barInsets = TopAppBarDefaults.windowInsets.asPaddingValues()
    TopAppBar(
        windowInsets = TopAppBarDefaults.windowInsets.only(WindowInsetsSides.Top),
        modifier = modifier.padding(
            start = maxOf(barInsets.calculateStartPadding(direction), contentInset),
            end = maxOf(barInsets.calculateEndPadding(direction), contentInset),
        ),
        title = {
            AnimatedVisibility(showTitle, enter = fadeIn(), exit = fadeOut()) { Text(title, color = colors.primary) }
        },
        navigationIcon = {
            if (onBack != null) {
                SymbolButton(
                    R.drawable.ic_arrow_back,
                    stringResource(R.string.navigate_back),
                    onBack,
                    Modifier.padding(start = GridUnit),
                )
            }
        },
        actions = {
            Row(Modifier.padding(end = GridUnit), verticalAlignment = Alignment.CenterVertically) { actions() }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = container,
            scrolledContainerColor = container,
            navigationIconContentColor = colors.primary,
            actionIconContentColor = colors.primary,
        ),
    )
}

/**
 * Native Android lists stretch on overscroll even when their content fits, but Compose only stretches a list that
 * can scroll. Set as a nested scroll parent of the list or page scrolled by [state], with its [overscroll] effect. While the list has nowhere to scroll, this starts the list's own overscroll stretch from leftover
 * drag. Once a stretch is in progress the list dispatches overscroll itself (growing, relaxing and releasing it),
 * so this steps aside rather than feeding the same effect twice.
 */
class StretchWhenContentFits(private val state: ScrollableState, private val overscroll: OverscrollEffect?) :
    NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        val effect = overscroll ?: return Offset.Zero
        val fits = !state.canScrollForward && !state.canScrollBackward
        val idle = !effect.isInProgress
        if (!fits || !idle || source != NestedScrollSource.UserInput || available == Offset.Zero) return Offset.Zero
        effect.applyToScroll(available, source) { Offset.Zero }
        return available
    }
}

/** A heading above a group of rows, in the secondary color after a generous gap. */
fun LazyListScope.groupHeader(title: String) {
    item(key = "header-$title") {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.semantics {
                heading()
            }.padding(start = PageMargin, end = PageMargin, top = GridUnit * 5, bottom = GridUnit),
        )
    }
}

/**
 * The layout every row shares, without a container: an optional 24dp [leading] icon in primary, the [title] in
 * primary over an optional [summary] in secondary, and optional [trailing] content in secondary.
 */
@Composable
fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    summary: (@Composable () -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(IconGap),
        // Read as one by a screen reader, title then summary, even when the row isn't tappable (a tappable row
        // merges its content already).
        modifier = modifier
            .semantics(mergeDescendants = true) {}
            .fillMaxWidth()
            .heightIn(min = GridUnit * 8)
            .padding(horizontal = PageMargin, vertical = RowPadding)
            .alpha(if (enabled) 1f else DISABLED_ALPHA),
    ) {
        if (leading != null) {
            Box(Modifier.size(IconSize), contentAlignment = Alignment.Center) {
                CompositionLocalProvider(LocalContentColor provides colors.primary, content = leading)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.primary)
            if (summary != null) {
                CompositionLocalProvider(LocalContentColor provides colors.secondary, content = summary)
            }
        }
        if (trailing != null) CompositionLocalProvider(LocalContentColor provides colors.secondary, content = trailing)
    }
}

private const val DISABLED_ALPHA = 0.38f

/** A tappable row that navigates or opens a dialog. */
@Composable
fun NavigationItem(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
) {
    SettingRow(
        title = title,
        modifier = modifier.clickable(enabled = enabled, onClick = onClick),
        summary = summary?.let { { Text(it) } },
        leading = leading,
        trailing = trailing,
        enabled = enabled,
    )
}

@Composable
fun SwitchItem(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
) {
    SettingRow(
        title = title,
        modifier = modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        ),
        summary = summary?.let { { Text(it) } },
        trailing = { LensSwitch(checked) },
        enabled = enabled,
    )
}

/**
 * A switch in the three colors: on is a solid primary track with a background thumb; off is the background with
 * a 2dp secondary outline and thumb.
 */
@Composable
fun LensSwitch(checked: Boolean, modifier: Modifier = Modifier, onCheckedChange: ((Boolean) -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        colors = SwitchDefaults.colors(
            checkedThumbColor = colors.background,
            checkedTrackColor = colors.primary,
            checkedBorderColor = colors.primary,
            uncheckedThumbColor = colors.secondary,
            uncheckedTrackColor = colors.background,
            uncheckedBorderColor = colors.secondary,
        ),
    )
}

/** A block of content inset onto the page margin with a row's vertical padding. */
@Composable
private fun SettingBlock(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().padding(horizontal = PageMargin, vertical = RowPadding), content = content)
}

/** A slider row whose value snaps to [step] increments within [range], with an optional [summary] under its title. */
@Composable
fun SliderItem(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    valueLabel: @Composable (Float) -> String,
    onValueChangeFinished: (Float) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    onValueChange: (Float) -> Unit = {},
) {
    // Track the drag locally and persist on release, so DataStore isn't written on every frame.
    // Rounded, as 2.5 / 0.1 is 24.99… in floating point.
    val steps = (((range.endInclusive - range.start) / step).roundToInt() - 1).coerceAtLeast(0)
    val state = rememberSliderState(value, steps, range)
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(value) { if (!dragging) state.value = value }
    val colors = MaterialTheme.colorScheme
    SettingBlock(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.primary,
                modifier = Modifier.weight(1f),
            )
            Text(valueLabel(state.value), style = MaterialTheme.typography.bodyLarge, color = colors.secondary)
        }
        if (summary != null) Text(summary, color = colors.secondary)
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
            colors = lensSliderColors(),
            modifier = Modifier.padding(top = GridUnit).semantics { contentDescription = title },
        )
    }
}

/** Primary up to the value and secondary beyond it, with no tick marks. */
@Composable
fun lensSliderColors(): SliderColors {
    val colors = MaterialTheme.colorScheme
    return SliderDefaults.colors(
        thumbColor = colors.primary,
        activeTrackColor = colors.primary,
        inactiveTrackColor = colors.secondary,
        activeTickColor = Color.Transparent,
        inactiveTickColor = Color.Transparent,
    )
}

/**
 * Pill toggle buttons for choosing one of a few options: the selected one filled with primary, the others with
 * secondary, each with the background color on top.
 */
@Composable
fun <T> ChoiceItem(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    SettingBlock(modifier) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.primary)
        Row(
            horizontalArrangement = Arrangement.spacedBy(GridUnit),
            modifier = Modifier.padding(top = GridUnit * 2).fillMaxWidth(),
        ) {
            options.forEach { (value, label) ->
                ToggleButton(
                    checked = value == selected,
                    onCheckedChange = { onSelect(value) },
                    shapes = ToggleButtonShapes(CircleShape, CircleShape, CircleShape),
                    colors = ToggleButtonDefaults.colors(
                        containerColor = colors.secondary,
                        contentColor = colors.background,
                        checkedContainerColor = colors.primary,
                        checkedContentColor = colors.background,
                    ),
                    modifier = Modifier.weight(1f).heightIn(min = GridUnit * 6).semantics { role = Role.RadioButton },
                ) {
                    Text(label, maxLines = 1)
                }
            }
        }
    }
}

/** Whether [color] would barely show against [background]. */
private fun lowContrast(color: Color, background: Color) = abs(color.luminance() - background.luminance()) < 0.08f

/**
 * A color shown as a filled circle, always in that color: it's what's being chosen. A color that would vanish
 * against the background (brown or black in the dark theme, white in the light) also gets a 2dp secondary outline
 * to mark its edge, the one fill with a stroke besides menus.
 */
@Composable
fun ColorSwatch(color: Color, modifier: Modifier = Modifier, size: Dp = GridUnit * 4) {
    val colors = MaterialTheme.colorScheme
    val swatch = modifier.size(size).background(color, CircleShape)
    Box(
        if (lowContrast(
                color,
                colors.background,
            )
        ) {
            swatch.border(StrokeWidth, colors.secondary, CircleShape)
        } else {
            swatch
        },
    )
}

val SwatchColors: List<Color> = listOf(
    0xFFF50057, 0xFFE53935, 0xFFD81B60, 0xFF8E24AA, 0xFF5E35B1, 0xFF3949AB,
    0xFF1E88E5, 0xFF039BE5, 0xFF00ACC1, 0xFF00897B, 0xFF43A047, 0xFF7CB342,
    0xFFC0CA33, 0xFFFDD835, 0xFFFFB300, 0xFFFB8C00, 0xFFF4511E, 0xFF6D4C41,
    0xFF757575, 0xFF546E7A, 0xFF263238, 0xFF000000, 0xFFF8BBD0, 0xFFFFFFFF,
).map { Color(it) }

/**
 * Picks a color from a swatch grid or a custom hue, or "match theme" (null).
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
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.background,
        titleContentColor = colors.primary,
        textContentColor = colors.primary,
        title = { Text(title) },
        confirmButton = {
            TextButton(onClick = { onConfirm(selection?.toArgb()) }) { Text(stringResource(R.string.done)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(GridUnit * 2)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(GridUnit * 2),
                    modifier = Modifier.fillMaxWidth().clickable(role = Role.RadioButton) { selection = null },
                ) {
                    SelectableSwatch(themeColor, selected = selection == null, description = null) { selection = null }
                    Text(stringResource(R.string.color_match_theme))
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(GridUnit),
                    verticalArrangement = Arrangement.spacedBy(GridUnit),
                ) {
                    SwatchColors.forEach { color ->
                        SelectableSwatch(color, selected = selection == color, description = colorName(color)) {
                            selection = color
                        }
                    }
                }
                Text(stringResource(R.string.color_custom), color = colors.secondary)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(GridUnit * 2),
                ) {
                    val custom = Color.hsv(hue, 0.85f, 0.95f)
                    SelectableSwatch(custom, selected = selection == custom, description = null) { selection = custom }
                    val hueLabel = stringResource(R.string.color_hue)
                    val hueState = rememberSliderState(hue, 0, 0f..359f)
                    Slider(
                        state = hueState,
                        onValueChange = {
                            hueState.value = it
                            hue = it
                            selection = Color.hsv(it, 0.85f, 0.95f)
                        },
                        colors = lensSliderColors(),
                        modifier = Modifier.height(GridUnit * 5).semantics { contentDescription = hueLabel },
                    )
                }
            }
        },
    )
}

/**
 * A swatch in a 40dp target. Selection is a 2dp primary ring around it, separate from the fill; a color that
 * would vanish against the background is outlined in secondary instead of filled.
 */
@Composable
private fun SelectableSwatch(color: Color, selected: Boolean, description: String?, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(GridUnit * 5)
            .then(if (selected) Modifier.border(StrokeWidth, colors.primary, CircleShape) else Modifier)
            .semantics {
                this.selected = selected
                description?.let { contentDescription = it }
            }
            .clickable(role = Role.RadioButton, onClick = onClick),
    ) {
        ColorSwatch(color, size = GridUnit * 3)
    }
}

private fun colorName(color: Color): String = "#%06X".format(color.toArgb() and 0xFFFFFF)

/** A search field drawn as a 2dp secondary pill outline, with no fill, showing [placeholder] while empty. */
@Composable
fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    /** Called by the keyboard's search action, which is offered only when this is given. */
    onSearch: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodyLarge.copy(color = colors.primary)
    // The field owns its text and reports each change; nothing else sets the query, so none flows back down.
    val field = rememberTextFieldState(query)
    val currentOnQueryChange by rememberUpdatedState(onQueryChange)
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect { currentOnQueryChange(it) } }
    BasicTextField(
        state = field,
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = if (onSearch !=
            null
        ) {
            KeyboardOptions(imeAction = ImeAction.Search)
        } else {
            KeyboardOptions.Default
        },
        onKeyboardAction = onSearch?.let { search -> KeyboardActionHandler { search() } },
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
                        Text(placeholder, style = style, color = colors.secondary)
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

/**
 * Keeps a pinned header ([LazyListScope.stickyHeader] with this [key]) just below the list's top content padding.
 * A lazy list pins its headers to the very top of the list, behind whatever that padding makes room for: a page's
 * top bar, or a sheet's drag handle. Once the header reaches the top, this moves it down by the padding it went
 * under, so it rests below the bar or handle as the list scrolls beneath it, like search on home. It stays above the
 * rows, and fills its own bounds and the padding with [background], so nothing shows half-cut above it.
 */
fun Modifier.pinnedBelowPadding(state: LazyListState, key: Any, background: Color): Modifier {
    // Where the header sits below the padding's lower edge, once lifted: never above it.
    fun top() = (state.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.offset ?: 0).coerceAtLeast(0)
    fun lift() = top() - (state.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.offset ?: 0)
    return zIndex(1f)
        .graphicsLayer { translationY = lift().toFloat() }
        .drawBehind {
            val padding = state.layoutInfo.beforeContentPadding.toFloat()
            drawRect(background)
            // The padding, wherever it is relative to the header: rows scrolled into it are hidden.
            drawRect(background, topLeft = Offset(0f, -top() - padding), size = Size(size.width, padding))
        }
}

/**
 * When [query] changes while the list is scrolled past its pinned search header (the item at [index]), scrolls back
 * so the results start just under it, as search on home does, rather than leaving the best matches hidden above.
 */
@Composable
fun ResultsFromTop(state: LazyListState, query: String, index: Int = 1) {
    LaunchedEffect(state, query) {
        val scrolledPast = state.firstVisibleItemIndex > index ||
            (state.firstVisibleItemIndex == index && state.firstVisibleItemScrollOffset > 0)
        if (scrolledPast) state.scrollToItem(index)
    }
}

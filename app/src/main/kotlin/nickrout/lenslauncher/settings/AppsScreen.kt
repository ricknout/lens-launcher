@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package nickrout.lenslauncher.settings

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlinx.coroutines.launch
import nickrout.lenslauncher.R
import nickrout.lenslauncher.apps.AppMenu
import nickrout.lenslauncher.apps.AppMenuActions
import nickrout.lenslauncher.apps.LocalAppGate
import nickrout.lenslauncher.data.apps.AppEntry
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.apps.IconChange
import nickrout.lenslauncher.data.launcher.AppShortcut
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.data.settings.SortType
import nickrout.lenslauncher.settings.components.AppCustomizeSheet
import nickrout.lenslauncher.settings.components.AppIcon
import nickrout.lenslauncher.settings.components.GridUnit
import nickrout.lenslauncher.settings.components.LensSwitch
import nickrout.lenslauncher.settings.components.MenuShape
import nickrout.lenslauncher.settings.components.PageMargin
import nickrout.lenslauncher.settings.components.ResetDefaultsButton
import nickrout.lenslauncher.settings.components.ResultsFromTop
import nickrout.lenslauncher.settings.components.SearchField
import nickrout.lenslauncher.settings.components.SearchFieldBottomPadding
import nickrout.lenslauncher.settings.components.SettingsScaffold
import nickrout.lenslauncher.settings.components.StrokeWidth
import nickrout.lenslauncher.settings.components.Symbol
import nickrout.lenslauncher.settings.components.SymbolButton
import nickrout.lenslauncher.settings.components.pinnedBelowPadding
import nickrout.lenslauncher.settings.pro.ProChip
import nickrout.lenslauncher.settings.pro.ProFeature
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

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
        SortType.CUSTOM -> R.string.sort_custom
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
    onOrderChange: (List<AppKey>) -> Unit = {},
    onLocked: (ProFeature) -> Unit = {},
    loadShortcuts: suspend (AppKey) -> List<AppShortcut> = { emptyList() },
    onShortcut: (AppShortcut) -> Unit = {},
    onCustomize: suspend (AppKey, String?, IconChange) -> Boolean = { _, _, _ -> true },
    onOpen: (AppKey) -> Unit = {},
    previewIcon: suspend (Uri, Int) -> Bitmap? = { _, _ -> null },
    onLockChange: (AppKey, Boolean) -> Unit = { _, _ -> },
) {
    var customizing by rememberSaveable { mutableStateOf<String?>(null) }
    // Opening an app or its shortcut, and locking it, go through the gate, which asks first for a locked app.
    val gate = LocalAppGate.current
    val scope = rememberCoroutineScope()
    val apps by rememberUpdatedState(state.apps)
    val open by rememberUpdatedState(onOpen)
    val lockChange by rememberUpdatedState(onLockChange)
    fun gated(key: AppKey, action: () -> Unit) {
        val entry = apps.firstOrNull { it.app.key == key }
        if (entry == null || !entry.locked) {
            action()
        } else {
            scope.launch { if (gate.mayOpen(key, entry.app.label, locked = true)) action() }
        }
    }
    val menuActions =
        remember(
            onAppInfo,
            onUninstall,
            onVisibleChange,
            loadShortcuts,
            onShortcut,
            onLocked,
            state.proOffered,
            state.proLocked,
        ) {
            AppMenuActions(
                loadShortcuts = loadShortcuts,
                onShortcut = { shortcut -> gated(shortcut.app) { onShortcut(shortcut) } },
                onAppInfo = onAppInfo,
                onHiddenChange = { key, hidden -> onVisibleChange(key, !hidden) },
                onUninstall = onUninstall,
                onCustomize = if (state.proOffered) { key -> customizing = key.id } else null,
                onLockChange = if (state.proOffered) {
                    { key, lock ->
                        val label = apps.firstOrNull { it.app.key == key }?.app?.label.orEmpty()
                        scope.launch { if (gate.mayChangeLock(key, label, lock)) lockChange(key, lock) }
                    }
                } else {
                    null
                },
                proLocked = state.proLocked,
                onLocked = onLocked,
            )
        }
    state.apps.firstOrNull { it.app.key.id == customizing }?.let { entry ->
        AppCustomizeSheet(
            entry = entry,
            onSave = { label, icon -> onCustomize(entry.app.key, label, icon) },
            previewIcon = previewIcon,
            onDismiss = { customizing = null },
        )
    }
    val colors = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    val haptics = LocalHapticFeedback.current
    // While an app is dragged, the order on screen leads; it's saved when the app is dropped.
    var order by remember(state.apps) { mutableStateOf(state.apps) }
    fun move(fromKey: Any?, toKey: Any?) {
        val from = order.indexOfFirst { it.app.key.id == fromKey }
        val to = order.indexOfFirst { it.app.key.id == toKey }
        if (from >= 0 && to >= 0) order = order.toMutableList().apply { add(to, removeAt(from)) }
    }
    val save = { onOrderChange(order.map { it.app.key }) }
    val reorder = rememberReorderableLazyListState(listState) { from, to ->
        move(from.key, to.key)
        haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
    }
    ResultsFromTop(listState, state.query)
    SettingsScaffold(
        title = stringResource(R.string.category_apps),
        onBack = onBack,
        listState = listState,
        actions = {
            ResetDefaultsButton(
                stringResource(R.string.reset_apps_message),
                enabled = state.hiddenCount > 0 || state.sortType != LauncherSettings().sortType,
            ) {
                onShowAll()
                onSortTypeChange(LauncherSettings().sortType)
            }
        },
    ) {
        // The search stays at the top as the apps scroll beneath it, as search on home does.
        stickyHeader(key = "search") {
            SearchField(
                state.query,
                onQueryChange,
                stringResource(R.string.search_apps),
                Modifier
                    .pinnedBelowPadding(listState, key = "search", background = MaterialTheme.colorScheme.background)
                    .padding(start = PageMargin, end = PageMargin, top = GridUnit, bottom = SearchFieldBottomPadding),
            )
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
                    SortChip(
                        sortType = state.sortType,
                        onChange = onSortTypeChange,
                        customOffered = state.proOffered,
                        customLocked = state.proLocked,
                        onLocked = { onLocked(ProFeature.CUSTOM_ORDER) },
                    )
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
        if (state.sortType == SortType.CUSTOM) {
            item(key = "reorder-hint") {
                Text(
                    stringResource(if (state.reorderable) R.string.reorder_hint else R.string.reorder_search_hint),
                    color = colors.secondary,
                    modifier = Modifier.padding(start = PageMargin, end = PageMargin, bottom = GridUnit),
                )
            }
        }
        if (state.loading) {
            item(key = "loading") {
                Box(Modifier.fillMaxWidth().padding(GridUnit * 4), contentAlignment = Alignment.Center) {
                    LoadingIndicator(color = colors.primary)
                }
            }
        }
        if (!state.loading && order.isEmpty() && state.query.isNotEmpty()) {
            item(key = "none") {
                Text(
                    stringResource(R.string.no_apps_found),
                    color = colors.secondary,
                    modifier = Modifier.padding(horizontal = PageMargin, vertical = GridUnit * 3),
                )
            }
        }
        itemsIndexed(order, key = { _, entry -> entry.app.key.id }) { index, entry ->
            ReorderableItem(reorder, key = entry.app.key.id, enabled = state.reorderable) { dragging ->
                val handle: (@Composable () -> Unit)? = if (state.reorderable) {
                    {
                        DragHandle(
                            label = entry.app.label,
                            onMoveUp = if (index > 0) {
                                { move(entry.app.key.id, order[index - 1].app.key.id).also { save() } }
                            } else {
                                null
                            },
                            onMoveDown = if (index < order.lastIndex) {
                                { move(entry.app.key.id, order[index + 1].app.key.id).also { save() } }
                            } else {
                                null
                            },
                            modifier = Modifier.draggableHandle(
                                onDragStarted = {
                                    haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                },
                                onDragStopped = {
                                    haptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
                                    save()
                                },
                            ),
                        )
                    }
                } else {
                    null
                }
                AppRow(
                    entry = entry,
                    onVisibleChange = { onVisibleChange(entry.app.key, it) },
                    onOpen = { gated(entry.app.key) { open(entry.app.key) } },
                    menuActions = menuActions,
                    handle = handle,
                    dragging = dragging,
                )
            }
        }
    }
}

/** Puts a trailing button's text or icon on the page margin: 12dp plus the button's own 12dp padding. */
private val TrailingButtonInset = PageMargin - 12.dp

/**
 * Space after an app's label (and lock), so the lock's glyph is as far from the switch as the switch is from the
 * menu's dots: the dots sit inside the button's 12dp padding and 10dp into their symbol, and the lock 4dp into its.
 */
private val LabelEndPadding = 12.dp + 10.dp - 4.dp

/** The sort order as an outlined pill chip, opening a menu of orders. */
@Composable
private fun SortChip(
    sortType: SortType,
    onChange: (SortType) -> Unit,
    customOffered: Boolean,
    customLocked: Boolean,
    onLocked: () -> Unit,
) {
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
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = MenuShape,
            containerColor = colors.background,
        ) {
            SortType.entries.filter { it != SortType.CUSTOM || customOffered }.forEach { type ->
                val selected = type == sortType
                val locked = type == SortType.CUSTOM && customLocked
                DropdownMenuItem(
                    text = {
                        Text(stringResource(type.labelRes), color = if (selected) colors.primary else colors.secondary)
                    },
                    trailingIcon = when {
                        locked -> {
                            { ProChip() }
                        }

                        selected -> {
                            { Symbol(R.drawable.ic_check, contentDescription = null, tint = colors.primary) }
                        }

                        else -> null
                    },
                    onClick = {
                        expanded = false
                        if (locked) onLocked() else onChange(type)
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
    onOpen: () -> Unit,
    menuActions: AppMenuActions,
    handle: (@Composable () -> Unit)? = null,
    dragging: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val visible = !entry.hidden
    val visibleLabel = stringResource(R.string.app_visible)
    val haptics = LocalHapticFeedback.current
    var menu by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GridUnit * 2),
        modifier = Modifier
            .fillMaxWidth()
            // A dragged row covers the rows it passes over, outlined in a pill to show it's lifted.
            .then(
                if (dragging) {
                    Modifier.background(colors.background).drawBehind {
                        liftedOutline(colors.primary)
                    }
                } else {
                    Modifier
                },
            )
            // A tap opens the app, as on home; a long press opens its menu, as the three dots do. Only the switch
            // hides it.
            .combinedClickable(
                onClickLabel = stringResource(R.string.open_app),
                onLongClickLabel = stringResource(R.string.more_options),
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    menu = true
                },
                onClick = onOpen,
            )
            .heightIn(min = GridUnit * 9)
            .padding(
                start = if (handle != null) TrailingButtonInset else PageMargin,
                end = TrailingButtonInset,
                top = GridUnit,
                bottom = GridUnit,
            ),
    ) {
        handle?.invoke()
        AppIcon(remember(entry.app.icon) { entry.app.icon.asImageBitmap() }, GridUnit * 5)
        // The label stops short of the switch by as much as the switch is from the menu's dots, as seen, and a long
        // one is cut short before the lock.
        Column(Modifier.weight(1f).padding(end = LabelEndPadding)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(GridUnit),
            ) {
                // A label cut short still takes all its room, past where the ellipsis ends; it's narrowed to the
                // ellipsis, so the lock follows as closely as it does a short label.
                var textEnd by remember { mutableStateOf<Float?>(null) }
                Text(
                    entry.app.label,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { textEnd = it.getLineRight(0) },
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            val width = textEnd?.let { ceil(it).toInt().coerceAtMost(placeable.width) }
                                ?: placeable.width
                            layout(width, placeable.height) { placeable.place(0, 0) }
                        },
                )
                if (entry.locked) {
                    Symbol(
                        R.drawable.ic_lock,
                        contentDescription = stringResource(R.string.app_locked),
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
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
        LensSwitch(visible, Modifier.semantics { contentDescription = visibleLabel }, onCheckedChange = onVisibleChange)
        Box {
            CompositionLocalProvider(LocalContentColor provides colors.secondary) {
                SymbolButton(R.drawable.ic_more_vert, stringResource(R.string.more_options), { menu = true })
            }
            AppMenu(
                entry.app.key,
                entry.hidden,
                expanded = menu,
                onDismiss = { menu = false },
                actions = menuActions,
                locked = entry.locked,
            )
        }
    }
}

/** A 2dp pill around the row, inset from the screen's edges by a grid unit. */
private fun DrawScope.liftedOutline(color: Color) {
    val stroke = StrokeWidth.toPx()
    val inset = GridUnit.toPx() + stroke / 2
    drawRoundRect(
        color = color,
        topLeft = Offset(inset, stroke / 2),
        size = Size(size.width - 2 * inset, size.height - stroke),
        cornerRadius = CornerRadius((size.height - stroke) / 2),
        style = Stroke(stroke),
    )
}

/**
 * The handle an app is dragged by, sized as an icon button so its symbol sits on the page margin. TalkBack users
 * move the app with its Move up and Move down actions instead.
 */
@Composable
private fun DragHandle(
    label: String,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.reorder_app, label)
    val moveUp = stringResource(R.string.move_up)
    val moveDown = stringResource(R.string.move_down)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(GridUnit * 6)
            .semantics {
                contentDescription = description
                customActions = listOfNotNull(
                    onMoveUp?.let { CustomAccessibilityAction(moveUp) { it().let { true } } },
                    onMoveDown?.let { CustomAccessibilityAction(moveDown) { it().let { true } } },
                )
            },
    ) {
        Symbol(R.drawable.ic_drag_indicator, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
    }
}

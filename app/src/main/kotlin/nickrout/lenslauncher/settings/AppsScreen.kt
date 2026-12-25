@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package nickrout.lenslauncher.settings

import android.graphics.Bitmap
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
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
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlinx.coroutines.launch
import nickrout.lenslauncher.R
import nickrout.lenslauncher.apps.AppMenu
import nickrout.lenslauncher.apps.AppMenuActions
import nickrout.lenslauncher.apps.DeleteFolderDialog
import nickrout.lenslauncher.apps.FolderNameSheet
import nickrout.lenslauncher.apps.LocalAppGate
import nickrout.lenslauncher.apps.MoveToFolderSheet
import nickrout.lenslauncher.data.apps.AppEntry
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.apps.IconChange
import nickrout.lenslauncher.data.launcher.AppShortcut
import nickrout.lenslauncher.data.settings.GroupingType
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.data.settings.SortType
import nickrout.lenslauncher.settings.components.AppCustomizeSheet
import nickrout.lenslauncher.settings.components.AppIcon
import nickrout.lenslauncher.settings.components.GridUnit
import nickrout.lenslauncher.settings.components.LensDropdownMenu
import nickrout.lenslauncher.settings.components.LensSwitch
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
import sh.calvin.reorderable.rememberScroller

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

val GroupingType.labelRes: Int
    get() = when (this) {
        GroupingType.NONE -> R.string.grouping_none
        GroupingType.FIRST_LETTER -> R.string.grouping_first_letter
        GroupingType.CATEGORY -> R.string.grouping_category
        GroupingType.WORK_PROFILE -> R.string.grouping_work_profile
        GroupingType.FOLDERS -> R.string.grouping_folders
    }

@Composable
fun AppsScreen(
    state: AppsUiState,
    onQueryChange: (String) -> Unit,
    onVisibleChange: (AppKey, Boolean) -> Unit,
    onShowAll: () -> Unit,
    onSortTypeChange: (SortType) -> Unit,
    onGroupingChange: (GroupingType) -> Unit = {},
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
    /** Adds a folder with the name, moving the app into it if given. */
    onCreateFolder: (String, AppKey?) -> Unit = { _, _ -> },
    onRenameFolder: (Long, String) -> Unit = { _, _ -> },
    onDeleteFolder: (Long) -> Unit = {},
    onMoveToFolder: (AppKey, Long?) -> Unit = { _, _ -> },
    /** Saves a drop in Folders mode: the custom order, and the apps it moved into another folder (or none). */
    onReorder: (List<AppKey>, Map<AppKey, Long?>) -> Unit = { keys, _ -> onOrderChange(keys) },
) {
    var customizing by rememberSaveable { mutableStateOf<String?>(null) }
    val foldersMode = state.grouping == GroupingType.FOLDERS
    // The app whose Move to folder sheet is open, the folder being renamed or deleted, and whether one is being named.
    var moving by rememberSaveable { mutableStateOf<String?>(null) }
    var renaming by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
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
            foldersMode,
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
                onMoveToFolder = if (foldersMode) { key -> moving = key.id } else null,
                proLocked = state.proLocked,
                onLocked = onLocked,
            )
        }
    state.apps.firstOrNull { it.app.key.id == moving }?.let { entry ->
        MoveToFolderSheet(
            folders = state.folders,
            current = entry.folderId,
            onMove = { onMoveToFolder(entry.app.key, it) },
            onMoveToNew = { onCreateFolder(it, entry.app.key) },
            onDismiss = { moving = null },
        )
    }
    if (creating) {
        FolderNameSheet(
            title = stringResource(R.string.new_folder),
            initial = "",
            onSave = { onCreateFolder(it, null) },
            onDismiss = { creating = false },
        )
    }
    state.folders.firstOrNull { it.id == renaming }?.let { folder ->
        FolderNameSheet(
            title = stringResource(R.string.rename_folder),
            initial = folder.name,
            onSave = { onRenameFolder(folder.id, it) },
            onDismiss = { renaming = null },
        )
    }
    state.folders.firstOrNull { it.id == deleting }?.let { folder ->
        DeleteFolderDialog(folder.name, onDelete = { onDeleteFolder(folder.id) }, onDismiss = { deleting = null })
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
    // Grouped, the list runs group by group, and each app's section is the run it's in.
    val listed = remember(state.apps, state.sections) {
        if (state.sections.isEmpty()) state.apps else state.sections.flatMap { it.apps }
    }
    val sectionOf = remember(state.sections) {
        state.sections.flatMapIndexed { index, section -> section.apps.map { it.app.key.id to index } }.toMap()
    }
    // While an app is dragged, the order on screen leads; it's saved when the app is dropped. So do the sections apps
    // have been dragged into, in Folders mode.
    var order by remember(listed) { mutableStateOf(listed) }
    var movedTo by remember(listed) { mutableStateOf(emptyMap<Any, Int>()) }
    fun sectionFor(key: Any?): Int? = movedTo[key] ?: sectionOf[key]

    // The section of the app being dragged. Outside Folders mode, only its own section's rows make way for it: the
    // list would otherwise expect a row from another section to swap with it, and jump when that move is refused.
    var draggingSection by remember { mutableStateOf<Int?>(null) }
    val crossesSections = foldersMode

    // An app moves only within its group, as the group an app is in doesn't come from where it's put, except into
    // another folder (or out of one) in Folders mode. Across a heading, the heading moves past the app: the app joins
    // the section beyond it where it is.
    fun move(fromKey: Any?, toKey: Any?) {
        val fromSection = sectionFor(fromKey)
        val toSection = sectionFor(toKey)
        val from = order.indexOfFirst { it.app.key.id == fromKey }
        val to = order.indexOfFirst { it.app.key.id == toKey }
        if (from < 0 || to < 0) return
        if (fromSection != toSection) {
            if (!crossesSections || fromKey == null || toSection == null) return
            movedTo = movedTo + (fromKey to toSection)
            if (kotlin.math.abs(from - to) == 1) return
        }
        order = order.toMutableList().apply { add(to, removeAt(from)) }
    }
    val save = {
        val moves = movedTo.mapNotNull { (key, section) ->
            val entry = order.firstOrNull { it.app.key.id == key } ?: return@mapNotNull null
            val folder = state.sections[section].folder?.id
            (entry.app.key to folder).takeIf { folder != entry.folderId }
        }.toMap()
        if (moves.isEmpty()) onOrderChange(order.map { it.app.key }) else onReorder(order.map { it.app.key }, moves)
    }

    // Dragged toward the screen's edge, an app scrolls the list only as far as its own section's end, as it stops at
    // the top of the list, so its place in the list never scrolls out of sight while no row can make way for it.
    val currentOrder by rememberUpdatedState(order)
    val currentSectionOf by rememberUpdatedState(sectionOf)
    val currentCrosses by rememberUpdatedState(crossesSections)
    val sectionScroll = remember(listState) {
        SectionScrollState(listState) { delta ->
            val section = draggingSection
            val keys = currentOrder.map { it.app.key.id }.filter { currentSectionOf[it] == section }
            if (section == null || keys.isEmpty() || currentCrosses) {
                delta
            } else {
                scrollRoom(listState.layoutInfo, sectionKey(section), keys, delta)
            }
        }
    }
    val scroller = rememberScroller(
        sectionScroll,
        pixelAmountProvider = { listState.layoutInfo.viewportSize.height * DRAG_SCROLL_AMOUNT },
    )
    val reorder = rememberReorderableLazyListState(listState, scroller = scroller) { from, to ->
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
                enabled = state.hiddenCount > 0 ||
                    state.sortType != LauncherSettings().sortType ||
                    state.grouping != LauncherSettings().grouping,
            ) {
                onShowAll()
                onSortTypeChange(LauncherSettings().sortType)
                onGroupingChange(LauncherSettings().grouping)
            }
        },
    ) {
        // The search stays at the top as the apps scroll beneath it, as search on home does.
        stickyHeader(key = SEARCH_KEY) {
            SearchField(
                state.query,
                onQueryChange,
                stringResource(R.string.search_apps),
                Modifier
                    .pinnedBelowPadding(listState, key = SEARCH_KEY, background = MaterialTheme.colorScheme.background)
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
                    ChoiceChip(
                        symbol = R.drawable.ic_sort,
                        description = stringResource(R.string.sort_by),
                        selected = state.sortType,
                        choices = SortType.entries.filter { it != SortType.CUSTOM || state.proOffered },
                        label = { it.labelRes },
                        isLocked = { it == SortType.CUSTOM && state.proLocked },
                        onChange = onSortTypeChange,
                        onLocked = { onLocked(ProFeature.CUSTOM_ORDER) },
                    )
                }
                Box(Modifier.heightIn(min = GridUnit * 6), contentAlignment = Alignment.CenterStart) {
                    ChoiceChip(
                        symbol = R.drawable.ic_folder,
                        description = stringResource(R.string.group_by),
                        selected = state.grouping,
                        choices = GroupingType.entries.filter { !it.isPro || state.proOffered },
                        label = { it.labelRes },
                        isLocked = { it.isPro && state.proLocked },
                        onChange = onGroupingChange,
                        onLocked = { onLocked(ProFeature.FOLDERS) },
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
        if (foldersMode) {
            item(key = "new-folder") {
                TextButton(
                    onClick = { creating = true },
                    modifier = Modifier.padding(start = TrailingButtonInset, bottom = GridUnit),
                ) {
                    Symbol(R.drawable.ic_create_new_folder, contentDescription = null)
                    Spacer(Modifier.width(GridUnit))
                    Text(stringResource(R.string.new_folder))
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
        if (!state.loading && order.isEmpty() && state.query.isNotEmpty()) {
            item(key = "none") {
                Text(
                    stringResource(R.string.no_apps_found),
                    color = colors.secondary,
                    modifier = Modifier.padding(horizontal = PageMargin, vertical = GridUnit * 3),
                )
            }
        }
        val counts = order.groupingBy { sectionFor(it.app.key.id) }.eachCount()

        @Composable
        fun header(section: Int) {
            val folder = state.sections[section].folder
            SectionHeader(
                state.sections[section].title.orEmpty(),
                counts[section] ?: 0,
                state.reorderable,
                onRename = folder?.let { { renaming = it.id } },
                onDelete = folder?.let { { deleting = it.id } },
            )
        }
        order.forEachIndexed { index, entry ->
            val section = sectionFor(entry.app.key.id)
            val previous = order.getOrNull(index - 1)?.let { sectionFor(it.app.key.id) }
            if (section != null && section != previous) {
                if (state.sections[section].title != null) {
                    item(key = sectionKey(section)) { header(section) }
                } else if (index > 0) {
                    // Apps outside a group, set apart from the group above them as groups are.
                    item(key = sectionKey(section)) { Spacer(Modifier.height(GridUnit * 5)) }
                }
            }
            item(key = entry.app.key.id) {
                ReorderableItem(
                    reorder,
                    key = entry.app.key.id,
                    enabled = state.reorderable &&
                        (crossesSections || draggingSection == null || draggingSection == section),
                ) { dragging ->
                    val handle: (@Composable () -> Unit)? = if (state.reorderable) {
                        {
                            DragHandle(
                                label = entry.app.label,
                                onMoveUp = if (index > 0 &&
                                    (crossesSections || sectionFor(order[index - 1].app.key.id) == section)
                                ) {
                                    { move(entry.app.key.id, order[index - 1].app.key.id).also { save() } }
                                } else {
                                    null
                                },
                                onMoveDown = if (index < order.lastIndex &&
                                    (crossesSections || sectionFor(order[index + 1].app.key.id) == section)
                                ) {
                                    { move(entry.app.key.id, order[index + 1].app.key.id).also { save() } }
                                } else {
                                    null
                                },
                                modifier = Modifier.draggableHandle(
                                    onDragStarted = {
                                        draggingSection = section
                                        haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                    },
                                    onDragStopped = {
                                        draggingSection = null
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
        // Folders with no apps yet come last, each a heading over a hint of how to fill it.
        if (state.query.isBlank()) {
            state.sections.forEachIndexed { section, it ->
                if (it.folder != null && counts[section] == null) {
                    item(key = sectionKey(section)) {
                        Column {
                            header(section)
                            Text(
                                stringResource(R.string.empty_folder_hint),
                                color = colors.secondary,
                                modifier = Modifier.padding(horizontal = PageMargin, vertical = GridUnit),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The key of [section]'s heading, or the space above it. */
private fun sectionKey(section: Int) = "section-$section"

private const val SEARCH_KEY = "search"

/** How far a drag at the list's edge scrolls it each step, of its height: the reorder library's own amount. */
private const val DRAG_SCROLL_AMOUNT = 0.05f

/**
 * How much of [delta] the list may scroll while an app in the section of [keys] (its apps, in order) is dragged: up
 * to the section's last app reaching the bottom, or its heading ([headingKey]), or its first app, reaching the pinned
 * search field.
 */
private fun scrollRoom(info: LazyListLayoutInfo, headingKey: Any, keys: List<Any>, delta: Float): Float {
    val visible = info.visibleItemsInfo
    return if (delta > 0f) {
        // A last app that isn't showing is further down, as the dragged app is always showing.
        val last = visible.firstOrNull { it.key == keys.last() } ?: return delta
        val end = info.viewportEndOffset - info.afterContentPadding
        delta.coerceAtMost((last.offset + last.size - end).coerceAtLeast(0).toFloat())
    } else {
        val first = visible.firstOrNull { it.key == headingKey }
            ?: visible.firstOrNull { it.key == keys.first() }
            ?: return delta
        val top = visible.firstOrNull { it.key == SEARCH_KEY }?.let { it.offset + it.size }
            ?: (info.viewportStartOffset + info.beforeContentPadding)
        delta.coerceAtLeast((first.offset - top).coerceAtMost(0).toFloat())
    }
}

/** [list], scrolling only as far as [room] allows each delta, for the reorder library's scrolling at the edges. */
private class SectionScrollState(private val list: LazyListState, private val room: (Float) -> Float) :
    ScrollableState by list {
    override suspend fun scroll(scrollPriority: MutatePriority, block: suspend ScrollScope.() -> Unit) =
        list.scroll(scrollPriority) {
            val scope = this
            object : ScrollScope {
                override fun scrollBy(pixels: Float): Float = scope.scrollBy(room(pixels))
            }.block()
        }

    override fun dispatchRawDelta(delta: Float): Float = list.dispatchRawDelta(room(delta))

    override val canScrollForward: Boolean get() = list.canScrollForward && room(1f) > 0f
    override val canScrollBackward: Boolean get() = list.canScrollBackward && room(-1f) < 0f
}

/** Puts a trailing button's text or icon on the page margin: 12dp plus the button's own 12dp padding. */
private val TrailingButtonInset = PageMargin - 12.dp

/** An app's icon in its row. */
private val AppIconSize = GridUnit * 5

/** An app's drag handle, as wide as an icon button, as its menu button is. */
private val DragHandleSize = GridUnit * 6

/**
 * Space after an app's label (and lock), so the lock's glyph is as far from the switch as the switch is from the
 * menu's dots: the dots sit inside the button's 12dp padding and 10dp into their symbol, and the lock 4dp into its.
 */
private val LabelEndPadding = 12.dp + 10.dp - 4.dp

/**
 * A group's title and how many apps it holds, as a heading, lined up with the rows beneath: the title's first letter
 * centered over the apps' icons (past their drag handles when [reorderable]), and the count over their menus' dots.
 * A folder's heading has its menu there instead, to rename ([onRename]) or delete it ([onDelete]), with the count
 * after its title.
 */
@Composable
private fun SectionHeader(
    title: String,
    count: Int,
    reorderable: Boolean,
    onRename: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val description = pluralStringResource(R.plurals.group_header, count, title, count)
    val iconStart = if (reorderable) TrailingButtonInset + DragHandleSize + GridUnit * 2 else PageMargin
    var firstLetterWidth by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val folder = onRename != null || onDelete != null
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = TrailingButtonInset, top = GridUnit * 5, bottom = GridUnit),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GridUnit * 2),
            modifier = Modifier
                .weight(1f)
                .semantics(mergeDescendants = true) {
                    heading()
                    contentDescription = description
                }
                .padding(start = iconStart + AppIconSize / 2 - with(density) { firstLetterWidth.toDp() } / 2),
        ) {
            Text(
                title,
                color = colors.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { layout ->
                    if (layout.layoutInput.text.isNotEmpty()) firstLetterWidth = layout.getBoundingBox(0).width
                },
                modifier = Modifier.weight(1f, fill = !folder),
            )
            if (folder) Text(count.toString(), color = colors.secondary, maxLines = 1)
        }
        if (folder) {
            var menu by remember { mutableStateOf(false) }
            Box {
                CompositionLocalProvider(LocalContentColor provides colors.secondary) {
                    SymbolButton(
                        R.drawable.ic_more_vert,
                        stringResource(R.string.folder_options, title),
                        { menu = true },
                    )
                }
                LensDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    onRename?.let { rename ->
                        FolderMenuItem(R.drawable.ic_edit, R.string.rename_folder) {
                            menu = false
                            rename()
                        }
                    }
                    onDelete?.let { delete ->
                        FolderMenuItem(R.drawable.ic_delete, R.string.delete_folder) {
                            menu = false
                            delete()
                        }
                    }
                }
            }
        } else {
            Box(Modifier.width(DragHandleSize), contentAlignment = Alignment.Center) {
                Text(count.toString(), color = colors.secondary, maxLines = 1)
            }
        }
    }
}

@Composable
private fun FolderMenuItem(@DrawableRes icon: Int, label: Int, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    DropdownMenuItem(
        text = { Text(stringResource(label), color = colors.primary) },
        leadingIcon = { Symbol(icon, contentDescription = null, tint = colors.primary) },
        onClick = onClick,
    )
}

/** A choice of [choices], such as the sort order, as an outlined pill chip opening a menu of them. */
@Composable
private fun <T> ChoiceChip(
    @DrawableRes symbol: Int,
    description: String,
    selected: T,
    choices: List<T>,
    label: (T) -> Int,
    isLocked: (T) -> Boolean,
    onChange: (T) -> Unit,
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
                Symbol(symbol, contentDescription = description)
                Text(stringResource(label(selected)))
            }
        }
        LensDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            choices.forEach { choice ->
                val isSelected = choice == selected
                val locked = isLocked(choice)
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(label(choice)),
                            color = if (isSelected) colors.primary else colors.secondary,
                        )
                    },
                    trailingIcon = when {
                        locked -> {
                            { ProChip() }
                        }

                        isSelected -> {
                            { Symbol(R.drawable.ic_check, contentDescription = null, tint = colors.primary) }
                        }

                        else -> null
                    },
                    onClick = {
                        expanded = false
                        if (locked) onLocked() else onChange(choice)
                    },
                    modifier = Modifier.semantics { this.selected = isSelected },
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
        AppIcon(remember(entry.app.icon) { entry.app.icon.asImageBitmap() }, AppIconSize)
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
            .size(DragHandleSize)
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

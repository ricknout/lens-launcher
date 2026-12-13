package nickrout.lenslauncher.home

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpSize
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.apps.IconChange
import nickrout.lenslauncher.data.launcher.AppShortcut
import nickrout.lenslauncher.data.widgets.HomeWidget
import nickrout.lenslauncher.lens.LensGrid
import nickrout.lenslauncher.lens.LensInsets
import nickrout.lenslauncher.lens.LensItem
import nickrout.lenslauncher.lens.LensMenuEntry
import nickrout.lenslauncher.lens.lensBackground
import nickrout.lenslauncher.lens.toLensStyle
import nickrout.lenslauncher.lens.twoFingerSwipes
import nickrout.lenslauncher.settings.components.AppCustomizeSheet
import nickrout.lenslauncher.widgets.LocalWallpaperContent
import nickrout.lenslauncher.widgets.MAX_ROWS
import nickrout.lenslauncher.widgets.SpanLimits
import nickrout.lenslauncher.widgets.WallpaperContent
import nickrout.lenslauncher.widgets.WidgetChoice
import nickrout.lenslauncher.widgets.WidgetGridSize
import nickrout.lenslauncher.widgets.WidgetPickerSheet
import nickrout.lenslauncher.widgets.WidgetsPage

/** What the app menu on the lens can do. */
class HomeMenuActions(
    val loadShortcuts: suspend (AppKey) -> List<AppShortcut> = { emptyList() },
    val onShortcut: (AppShortcut) -> Unit = {},
    val onAppInfo: (AppKey) -> Unit = {},
    val onHide: (AppKey) -> Unit = {},
    val onUninstall: (AppKey) -> Unit = {},
    val onCustomize: suspend (AppKey, String?, IconChange) -> Boolean = { _, _, _ -> true },
    /** Locks the app ([Boolean] true) or removes its lock, asking the user first. */
    val onLockChange: (AppKey, Boolean) -> Unit = { _, _ -> },
    val previewIcon: suspend (Uri, Int) -> Bitmap? = { _, _ -> null },
)

/** What the widgets page can do, and how it draws each widget. */
class HomeWidgetActions(
    val limits: (HomeWidget, WidgetGridSize) -> SpanLimits = { _, grid -> SpanLimits(1, grid.columns, 1, MAX_ROWS) },
    val onResize: (Int, Int, Int) -> Unit = { _, _, _ -> },
    val onReorder: (List<Int>) -> Unit = {},
    val onRemove: (Int) -> Unit = {},
    /** The widgets that can be added, kept loaded by home; null until they first load. */
    val choices: StateFlow<List<WidgetChoice>?> = MutableStateFlow(emptyList()),
    val onPick: (WidgetChoice) -> Unit = {},
    val content: @Composable (HomeWidget, DpSize) -> Unit = { _, _ -> },
    /** What a screen reader calls each widget. */
    val label: (HomeWidget) -> String = { "" },
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    onLaunch: (LensItem, Rect) -> Unit,
    modifier: Modifier = Modifier,
    resetKey: Any? = null,
    menu: HomeMenuActions = HomeMenuActions(),
    widgetActions: HomeWidgetActions = HomeWidgetActions(),
    initialPage: HomePage = HomePage.LENS,
    /** What search starts with while it's open, or null while it's closed. */
    search: String? = null,
    onSearchChange: (String?) -> Unit = {},
    /** Opens an app found by search. @return whether it opened (a locked app may not) */
    onSearchOpen: suspend (LensItem) -> Boolean = { true },
    onNotifications: () -> Unit = {},
    onSettings: () -> Unit = {},
) {
    var customizing by rememberSaveable { mutableStateOf<String?>(null) }
    var editingWidget by remember { mutableStateOf<Int?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }
    // Without the widgets page (it's off, or Pro was lost), there's only the lens.
    val pageCount = if (state.widgetsPage) HomePage.entries.size else 1
    val pager = rememberPagerState(initialPage = initialPage.ordinal) { pageCount }
    val scope = rememberCoroutineScope()
    fun pageAt(index: Int) = HomePage.entries[index.coerceIn(0, pageCount - 1)]
    val current = pageAt(pager.targetPage)
    val settled = pageAt(pager.settledPage)
    fun show(page: HomePage) {
        scope.launch { pager.animateScrollToPage(page.ordinal) }
    }
    // Home, pressed again (a new resetKey), returns to the lens.
    var handledReset by remember { mutableStateOf(resetKey) }
    LaunchedEffect(resetKey) {
        if (resetKey != handledReset) {
            handledReset = resetKey
            editingWidget = null
            pager.animateScrollToPage(HomePage.LENS.ordinal)
        }
    }
    LaunchedEffect(pager.currentPage) { editingWidget = null }
    BackHandler(enabled = settled == HomePage.WIDGETS) {
        if (editingWidget != null) editingWidget = null else show(HomePage.LENS)
    }
    val appInfo = stringResource(R.string.app_info)
    val customize = stringResource(R.string.customize)
    val lock = stringResource(R.string.lock_app)
    val removeLock = stringResource(R.string.remove_lock)
    val hide = stringResource(R.string.hide_from_home)
    val uninstall = stringResource(R.string.uninstall)
    // The same menu as on the Apps screen, less Show (hidden apps aren't on the lens).
    val loadMenu: suspend (LensItem) -> List<LensMenuEntry> = { item ->
        val key = item.key
        val locked = state.entries[key]?.locked == true
        menu.loadShortcuts(key).map { shortcut ->
            LensMenuEntry(shortcut.label, shortcut.icon, R.drawable.ic_open_in_new, shortcut = true) {
                menu.onShortcut(shortcut)
            }
        } + listOf(
            LensMenuEntry(appInfo, symbol = R.drawable.ic_info) { menu.onAppInfo(key) },
            LensMenuEntry(customize, symbol = R.drawable.ic_edit) { customizing = key.id },
            if (locked) {
                LensMenuEntry(removeLock, symbol = R.drawable.ic_lock_open_right) { menu.onLockChange(key, false) }
            } else {
                LensMenuEntry(lock, symbol = R.drawable.ic_lock) { menu.onLockChange(key, true) }
            },
            LensMenuEntry(hide, symbol = R.drawable.ic_visibility_off) { menu.onHide(key) },
            LensMenuEntry(uninstall, symbol = R.drawable.ic_delete) { menu.onUninstall(key) },
        )
    }
    val style = state.settings.toLensStyle(MaterialTheme.colorScheme)
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val safe = WindowInsets.safeDrawing
    val indicator = if (state.indicator) with(density) { HomeIndicatorHeight.toPx() } else 0f
    val insets = LensInsets(
        left = safe.getLeft(density, direction).toFloat(),
        top = safe.getTop(density).toFloat(),
        right = safe.getRight(density, direction).toFloat(),
        bottom = safe.getBottom(density).toFloat() + indicator,
    )
    // The background stays still behind both pages, as a wallpaper does. The indicator changes pages, and from the
    // widgets page a swipe goes back to the lens; on the lens, swipes are the lens's own.
    // Two-finger swipes work on both pages: the lens finds them itself, and the widgets page through a detector.
    val swipeUp: (() -> Unit)? = if (state.swipeUpToSearch) ({ onSearchChange("") }) else null
    val swipeDown: (() -> Unit)? = if (state.swipeDownForNotifications) onNotifications else null
    val scrim = if (LocalWallpaperContent.current == WallpaperContent.Dark) Color.White else Color.Black
    Box(modifier.fillMaxSize().lensBackground(style, scrim)) {
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1,
            userScrollEnabled = settled == HomePage.WIDGETS && editingWidget == null,
            key = { it },
        ) { index ->
            // A screen reader finds only what's showing: not the other page, nor home behind search.
            val hidden = HomePage.entries[index] != settled || search != null
            Box(Modifier.fillMaxSize().then(if (hidden) Modifier.clearAndSetSemantics {} else Modifier)) {
                when (HomePage.entries[index]) {
                    HomePage.LENS -> LensGrid(
                        items = state.items,
                        style = style,
                        onLaunch = onLaunch,
                        insets = insets,
                        resetKey = resetKey,
                        holdDelayMs = if (state.appMenu) state.settings.holdDelayMs else null,
                        loadMenu = loadMenu,
                        drawBackground = false,
                        onSwipeUp = swipeUp,
                        onSwipeDown = swipeDown,
                        modifier = Modifier.fillMaxSize(),
                    )

                    HomePage.WIDGETS -> HomeWidgetsPage(
                        state,
                        editingWidget,
                        { editingWidget = it },
                        widgetActions,
                        onSwipeUp = swipeUp,
                        onSwipeDown = swipeDown,
                    ) {
                        picking = true
                    }
                }
            }
        }
        if (state.indicator) {
            HomeIndicator(
                current = current,
                onSelect = ::show,
                pages = state.widgetsPage,
                onSearch = if (state.searchButton) ({ onSearchChange("") }) else null,
                onSettings = if (state.settingsButton) onSettings else null,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(safe.only(WindowInsetsSides.Bottom))
                    .then(if (search != null) Modifier.clearAndSetSemantics {} else Modifier),
            )
        }
        AnimatedVisibility(visible = search != null, enter = fadeIn(), exit = fadeOut()) {
            SearchPage(
                items = state.searchItems,
                // What it opened with: it's kept as search closes, as the search value becomes null.
                initialQuery = remember { search.orEmpty() },
                onOpen = onSearchOpen,
                onClose = { onSearchChange(null) },
            )
        }
        if (state.loading) {
            val description = stringResource(R.string.loading_apps)
            LoadingIndicator(
                Modifier
                    .align(Alignment.Center)
                    .semantics { contentDescription = description },
            )
        }
    }
    if (picking) {
        val choices by widgetActions.choices.collectAsState()
        WidgetPickerSheet(choices, onPick = widgetActions.onPick, onDismiss = { picking = false })
    }
    state.entries.values.firstOrNull { it.app.key.id == customizing }?.let { entry ->
        AppCustomizeSheet(
            entry = entry,
            onSave = { label, icon -> menu.onCustomize(entry.app.key, label, icon) },
            previewIcon = menu.previewIcon,
            onDismiss = { customizing = null },
        )
    }
}

/** The widgets page, inside the window's insets and above the indicator. */
@Composable
private fun HomeWidgetsPage(
    state: HomeUiState,
    editing: Int?,
    onEditingChange: (Int?) -> Unit,
    widgetActions: HomeWidgetActions,
    onSwipeUp: (() -> Unit)?,
    onSwipeDown: (() -> Unit)?,
    onAdd: () -> Unit,
) {
    val direction = LocalLayoutDirection.current
    // As on the lens, a swipe confirms with a tick when launching does.
    val haptics = LocalHapticFeedback.current
    val tick = state.settings.hapticOnLaunch
    val upNow by rememberUpdatedState(onSwipeUp)
    val downNow by rememberUpdatedState(onSwipeDown)
    // Kept the same while a swipe stays on, so a redraw doesn't restart the detector under the fingers.
    val up = remember(onSwipeUp != null, tick) { onSwipeUp?.let { { confirm(tick, haptics) { upNow?.invoke() } } } }
    val down = remember(onSwipeDown != null, tick) {
        onSwipeDown?.let { { confirm(tick, haptics) { downNow?.invoke() } } }
    }
    val safePadding = WindowInsets.safeDrawing.asPaddingValues()
    WidgetsPage(
        widgets = state.widgets,
        editing = editing,
        onEditingChange = onEditingChange,
        limits = widgetActions.limits,
        onResize = widgetActions.onResize,
        onReorder = widgetActions.onReorder,
        onRemove = { id ->
            onEditingChange(null)
            widgetActions.onRemove(id)
        },
        onAdd = onAdd,
        contentPadding = PaddingValues(
            start = safePadding.calculateStartPadding(direction),
            top = safePadding.calculateTopPadding(),
            end = safePadding.calculateEndPadding(direction),
            bottom = safePadding.calculateBottomPadding() + HomeIndicatorHeight,
        ),
        content = widgetActions.content,
        label = widgetActions.label,
        // While a widget is edited, its frame takes every touch.
        modifier = if (editing ==
            null
        ) {
            Modifier.twoFingerSwipes(up, down)
        } else {
            Modifier
        },
    )
}

/** Runs [action], with a confirming tick first if [tick]. */
private fun confirm(tick: Boolean, haptics: HapticFeedback, action: () -> Unit) {
    if (tick) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
    action()
}

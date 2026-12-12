package nickrout.lenslauncher.home

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpSize
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.apps.IconChange
import nickrout.lenslauncher.data.launcher.AppShortcut
import nickrout.lenslauncher.data.widgets.HomeWidget
import nickrout.lenslauncher.data.widgets.WidgetLayout
import nickrout.lenslauncher.lens.LensGrid
import nickrout.lenslauncher.lens.LensInsets
import nickrout.lenslauncher.lens.LensItem
import nickrout.lenslauncher.lens.LensMenuEntry
import nickrout.lenslauncher.lens.toLensStyle
import nickrout.lenslauncher.settings.components.AppCustomizeSheet
import nickrout.lenslauncher.widgets.MAX_ROWS
import nickrout.lenslauncher.widgets.SpanLimits
import nickrout.lenslauncher.widgets.WidgetChoice
import nickrout.lenslauncher.widgets.WidgetPickerSheet
import nickrout.lenslauncher.widgets.WidgetsPage

/** Slides [page] into place as [progress] reaches its index, and off to its side otherwise. */
private fun Modifier.pageOffset(page: HomePage, progress: () -> Float): Modifier =
    graphicsLayer { translationX = (page.ordinal - progress()) * size.width }

/** What the app menu on the lens can do. */
class HomeMenuActions(
    val loadShortcuts: suspend (AppKey) -> List<AppShortcut> = { emptyList() },
    val onShortcut: (AppShortcut) -> Unit = {},
    val onAppInfo: (AppKey) -> Unit = {},
    val onHide: (AppKey) -> Unit = {},
    val onUninstall: (AppKey) -> Unit = {},
    val onCustomize: suspend (AppKey, String?, IconChange) -> Boolean = { _, _, _ -> true },
    val previewIcon: suspend (Uri, Int) -> Bitmap? = { _, _ -> null },
)

/** What the widgets page can do, and how it draws each widget. */
class HomeWidgetActions(
    val limits: (HomeWidget, Int, Int) -> SpanLimits = { _, _, _ -> SpanLimits(1, WidgetLayout.COLUMNS, 1, MAX_ROWS) },
    val onResize: (Int, Int, Int) -> Unit = { _, _, _ -> },
    val onReorder: (List<Int>) -> Unit = {},
    val onRemove: (Int) -> Unit = {},
    val loadChoices: suspend () -> List<WidgetChoice> = { emptyList() },
    val onPick: (WidgetChoice) -> Unit = {},
    val content: @Composable (HomeWidget, DpSize) -> Unit = { _, _ -> },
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
) {
    var customizing by rememberSaveable { mutableStateOf<String?>(null) }
    var page by rememberSaveable { mutableStateOf(initialPage) }
    var editingWidget by remember { mutableStateOf<Int?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }
    // Without the widgets page (it's off, or Pro was lost), there's only the lens.
    val current = if (state.widgetsPage) page else HomePage.LENS
    LaunchedEffect(resetKey) {
        page = HomePage.LENS
        editingWidget = null
    }
    LaunchedEffect(current) { editingWidget = null }
    BackHandler(enabled = current == HomePage.WIDGETS) {
        if (editingWidget != null) editingWidget = null else page = HomePage.LENS
    }
    val appInfo = stringResource(R.string.app_info)
    val customize = stringResource(R.string.customize)
    val hide = stringResource(R.string.hide_from_home)
    val uninstall = stringResource(R.string.uninstall)
    // The same menu as on the Apps screen, less Show (hidden apps aren't on the lens).
    val loadMenu: suspend (LensItem) -> List<LensMenuEntry> = { item ->
        val key = item.key
        menu.loadShortcuts(key).map { shortcut ->
            LensMenuEntry(shortcut.label, shortcut.icon, R.drawable.ic_open_in_new, shortcut = true) {
                menu.onShortcut(shortcut)
            }
        } + listOf(
            LensMenuEntry(appInfo, symbol = R.drawable.ic_info) { menu.onAppInfo(key) },
            LensMenuEntry(customize, symbol = R.drawable.ic_edit) { customizing = key.id },
            LensMenuEntry(hide, symbol = R.drawable.ic_visibility_off) { menu.onHide(key) },
            LensMenuEntry(uninstall, symbol = R.drawable.ic_delete) { menu.onUninstall(key) },
        )
    }
    val style = state.settings.toLensStyle(MaterialTheme.colorScheme)
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val safe = WindowInsets.safeDrawing
    val indicator = if (state.widgetsPage) with(density) { HomeIndicatorHeight.toPx() } else 0f
    val insets = LensInsets(
        left = safe.getLeft(density, direction).toFloat(),
        top = safe.getTop(density).toFloat(),
        right = safe.getRight(density, direction).toFloat(),
        bottom = safe.getBottom(density).toFloat() + indicator,
    )
    // Pages sit side by side and slide when the indicator changes them; one off screen takes no touches.
    val progress = animateFloatAsState(
        current.ordinal.toFloat(),
        MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "page",
    )
    Box(modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().pageOffset(HomePage.LENS) { progress.value }) {
            LensGrid(
                items = state.items,
                style = style,
                onLaunch = onLaunch,
                insets = insets,
                resetKey = resetKey,
                holdDelayMs = if (state.appMenu) state.settings.holdDelayMs else null,
                loadMenu = loadMenu,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (state.widgetsPage) {
            val safePadding = safe.asPaddingValues()
            WidgetsPage(
                widgets = state.widgets,
                editing = editingWidget,
                onEditingChange = { editingWidget = it },
                limits = widgetActions.limits,
                onResize = widgetActions.onResize,
                onReorder = widgetActions.onReorder,
                onRemove = { id ->
                    editingWidget = null
                    widgetActions.onRemove(id)
                },
                onAdd = { picking = true },
                contentPadding = PaddingValues(
                    start = safePadding.calculateStartPadding(direction),
                    top = safePadding.calculateTopPadding(),
                    end = safePadding.calculateEndPadding(direction),
                    bottom = safePadding.calculateBottomPadding() + HomeIndicatorHeight,
                ),
                modifier = Modifier.pageOffset(HomePage.WIDGETS) { progress.value },
                content = widgetActions.content,
            )
            HomeIndicator(
                current = current,
                onSelect = { page = it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(safe.only(WindowInsetsSides.Bottom)),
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
        val choices by produceState<List<WidgetChoice>?>(null) { value = widgetActions.loadChoices() }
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

package nickrout.lenslauncher.ui

import android.app.ActivityOptions
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import nickrout.lenslauncher.R
import nickrout.lenslauncher.apps.BiometricAuthenticator
import nickrout.lenslauncher.apps.LockGate
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.apps.AppSource
import nickrout.lenslauncher.data.launcher.HomeRole
import nickrout.lenslauncher.data.widgets.HomeWidget
import nickrout.lenslauncher.data.widgets.WidgetLayout
import nickrout.lenslauncher.home.HomeEvent
import nickrout.lenslauncher.home.HomeMenuActions
import nickrout.lenslauncher.home.HomeScreen
import nickrout.lenslauncher.home.HomeViewModel
import nickrout.lenslauncher.home.HomeWidgetActions
import nickrout.lenslauncher.home.NotificationShade
import nickrout.lenslauncher.home.rememberWallpaperContent
import nickrout.lenslauncher.lens.LensItem
import nickrout.lenslauncher.lens.toLensStyle
import nickrout.lenslauncher.settings.components.MaxContentWidth
import nickrout.lenslauncher.settings.components.PageMargin
import nickrout.lenslauncher.theme.LensTheme
import nickrout.lenslauncher.widgets.HostedWidget
import nickrout.lenslauncher.widgets.LocalWallpaperContent
import nickrout.lenslauncher.widgets.SpanLimits
import nickrout.lenslauncher.widgets.WallpaperContent
import nickrout.lenslauncher.widgets.WidgetCatalog
import nickrout.lenslauncher.widgets.WidgetCleanup
import nickrout.lenslauncher.widgets.WidgetGridSize
import nickrout.lenslauncher.widgets.WidgetHost
import nickrout.lenslauncher.widgets.WidgetIconSize
import nickrout.lenslauncher.widgets.WidgetPreviewMaxHeight
import nickrout.lenslauncher.widgets.defaultSpans
import nickrout.lenslauncher.widgets.limits
import nickrout.lenslauncher.widgets.sizeRules

private const val KEY_ADDING = "adding_widget"
private const val KEY_REPLACING = "replacing_widget"
private const val REQUEST_CONFIGURE_WIDGET = 1

/** The widgets page's side padding, which the grid's columns share the rest of the width beside. */
private const val WIDGET_SIDE_DP = 16

/** The home screen. Its class name is kept from 3.x so the default-home choice survives upgrades. */
@OptIn(ExperimentalCoroutinesApi::class)
@AndroidEntryPoint
class HomeActivity : FragmentActivity() {

    private val viewModel: HomeViewModel by viewModels()

    @Inject lateinit var homeRole: HomeRole

    @Inject lateinit var widgetHost: WidgetHost

    @Inject lateinit var widgetCatalog: WidgetCatalog

    @Inject lateinit var appSource: AppSource

    @Inject lateinit var widgetCleanup: WidgetCleanup

    /**
     * Removes an uninstalled app's widgets while home is open, in any profile. [WidgetPackageReceiver] covers the
     * main profile when Lens Launcher isn't running; an update never counts as removed.
     */
    private val packageRemovals = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) =
            widgetCleanup.appRemoved(packageName, user)

        override fun onPackageAdded(packageName: String, user: UserHandle) = Unit

        override fun onPackageChanged(packageName: String, user: UserHandle) = Unit

        override fun onPackagesAvailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) = Unit

        override fun onPackagesUnavailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) = Unit
    }

    // FragmentActivity, for the biometric prompt a locked app opens behind.
    private val gate by lazy { LockGate(this, BiometricAuthenticator(this)) }
    private var resetKey by mutableIntStateOf(0)

    /** What search starts with while it's open, or null while it's closed. */
    private var search by mutableStateOf<String?>(null)

    /** A widget being added: its new ID, and the ID of a lost widget it replaces, if any. */
    private var adding: Int? = null
    private var replacing: Int? = null

    private val bindWidget = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) configureWidget() else cancelWidget()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        getSystemService(LauncherApps::class.java).registerCallback(packageRemovals, Handler(Looper.getMainLooper()))
        savedInstanceState?.let { state ->
            adding = state.getInt(KEY_ADDING, -1).takeIf { it >= 0 }
            replacing = state.getInt(KEY_REPLACING, -1).takeIf { it >= 0 }
        }
        // Light icons suit most wallpapers; a light background color switches them to dark below.
        drawEdgeToEdge(lightSystemBars = false)
        // Back does nothing on a home screen, but leaves the lens when it is being tried out from Settings.
        onBackPressedDispatcher.addCallback(this) {
            if (!homeRole.isDefaultHome()) finish()
        }

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            LensTheme(state.settings.themeMode) {
                val background = state.settings.toLensStyle(MaterialTheme.colorScheme).backgroundColor
                val onBackground = rememberWallpaperContent(background)
                // The bars' icons follow what's behind them: home's background, or search's page over it.
                val searchPage = MaterialTheme.colorScheme.background
                val lightBars = if (search != null) {
                    searchPage.luminance() > 0.5f
                } else {
                    onBackground.darkContent
                }
                LaunchedEffect(lightBars) { setLightSystemBars(lightBars) }
                CompositionLocalProvider(LocalWallpaperContent provides onBackground) {
                    HomeScreen(
                        state = state,
                        onLaunch = ::launch,
                        resetKey = resetKey,
                        menu = menuActions,
                        widgetActions = widgetActions,
                        search = search,
                        onSearchChange = { search = it },
                        onSearchOpen = { item -> openFromSearch(item.key) },
                        onNotifications = { NotificationShade.open(this) },
                        onSettings = ::openSettings,
                        onGoogle = ::openGoogle,
                        renderIcon = viewModel::renderIcon,
                    )
                }
            }
        }

        // The widget picker's list loads while home is shown, as apps do, and again when apps change, so the
        // picker opens with it ready.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.map { it.widgetsPage }.distinctUntilChanged()
                    .flatMapLatest { on -> if (on) appSource.changes else emptyFlow() }
                    .collectLatest {
                        widgetCatalog.refresh(
                            previewWidthPx = px(pickerWidth()),
                            previewMaxHeightPx = px(WidgetPreviewMaxHeight),
                            iconPx = px(WidgetIconSize),
                            grid = widgetGrid(),
                        )
                    }
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { event ->
                    when (event) {
                        HomeEvent.AppNotFound ->
                            appNotFound()
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        widgetHost.startListening()
    }

    override fun onStop() {
        super.onStop()
        widgetHost.stopListening()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        adding?.let { outState.putInt(KEY_ADDING, it) }
        replacing?.let { outState.putInt(KEY_REPLACING, it) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            resetKey++
            search = null
        }
    }

    private val menuActions by lazy {
        HomeMenuActions(
            loadShortcuts = viewModel::shortcuts,
            onShortcut = { shortcut -> gated(shortcut.app) { viewModel.startShortcut(shortcut) } },
            onAppInfo = { if (!viewModel.openAppInfo(it)) appNotFound() },
            onHide = viewModel::hide,
            onShow = viewModel::show,
            onUninstall = { if (!viewModel.uninstall(it)) appNotFound() },
            onCustomize = viewModel::customize,
            onMoveToFolder = viewModel::moveToFolder,
            onMoveToNewFolder = viewModel::moveToNewFolder,
            onLockChange = { key, lock ->
                val label = viewModel.uiState.value.entries[key]?.app?.label.orEmpty()
                lifecycleScope.launch { if (gate.mayChangeLock(key, label, lock)) viewModel.setLocked(key, lock) }
            },
            previewIcon = viewModel::previewIcon,
        )
    }

    private val widgetActions by lazy {
        HomeWidgetActions(
            limits = { widget, grid ->
                val current = widget.colSpan to widget.rowSpan
                widgetHost.info(widget.id)?.sizeRules()?.limits(grid, current)
                    ?: SpanLimits(widget.colSpan, widget.colSpan, widget.rowSpan, widget.rowSpan)
            },
            onResize = viewModel::resizeWidget,
            onReorder = viewModel::reorderWidgets,
            onRemove = { id ->
                widgetHost.delete(id)
                viewModel.removeWidget(id)
            },
            choices = widgetCatalog.choices,
            onPick = { addWidget(it.info) },
            label = { widget -> widgetHost.info(widget.id)?.loadLabel(packageManager).orEmpty() },
            content = { widget, size ->
                HostedWidget(widgetHost, widget, size, onAddAgain = { lost ->
                    lifecycleScope.launch {
                        val choice = widgetHost.choiceFor(lost, widgetGrid())
                        if (choice == null) {
                            Toast.makeText(this@HomeActivity, R.string.widget_not_available, Toast.LENGTH_SHORT).show()
                        } else {
                            addWidget(choice.info, replacing = lost.id)
                        }
                    }
                })
            },
        )
    }

    override fun onDestroy() {
        getSystemService(LauncherApps::class.java).unregisterCallback(packageRemovals)
        super.onDestroy()
    }

    private fun appNotFound() = Toast.makeText(this, R.string.error_app_not_found, Toast.LENGTH_SHORT).show()

    /** The width of the picker's content: the sheet, as wide as the screen up to its widest, inside its margins. */
    private fun pickerWidth(): Dp = minOf(resources.configuration.screenWidthDp.dp, MaxContentWidth) - PageMargin * 2

    private fun px(dp: Dp) = (dp.value * resources.displayMetrics.density).roundToInt()

    /** Adds [info]'s widget: binds it (asking first if Lens Launcher can't yet), then sets it up if it needs that. */
    private fun addWidget(info: AppWidgetProviderInfo, replacing: Int? = null) {
        val id = widgetHost.allocate()
        adding = id
        this.replacing = replacing
        if (widgetHost.bind(id, info)) {
            configureWidget()
        } else {
            bindWidget.launch(
                Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile),
            )
        }
    }

    private fun configureWidget() {
        val id = adding ?: return
        val info = widgetHost.info(id) ?: return cancelWidget()
        when {
            !widgetHost.needsConfiguring(info) -> commitWidget()
            !widgetHost.startConfiguring(this, id, REQUEST_CONFIGURE_WIDGET) -> cancelWidget()
        }
    }

    @Deprecated("The widget host starts set-up activities for a result only through this.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode != REQUEST_CONFIGURE_WIDGET) {
            @Suppress("DEPRECATION")
            super.onActivityResult(requestCode, resultCode, data)
            return
        }
        if (resultCode == RESULT_OK) commitWidget() else cancelWidget()
    }

    /** The grid as it's laid out upright, so a widget starts at the same size whichever way the screen is turned. */
    private fun widgetGrid(): WidgetGridSize {
        val density = resources.displayMetrics.density
        val shortSide = resources.configuration.smallestScreenWidthDp
        val columns = WidgetLayout.columnsFor(shortSide)
        return WidgetGridSize(
            columns = columns,
            columnPx = ((shortSide - 2 * WIDGET_SIDE_DP) * density / columns).roundToInt(),
            rowPx = (WidgetLayout.ROW_HEIGHT_DP * density).roundToInt(),
        )
    }

    private fun commitWidget() {
        val id = adding ?: return
        val info = widgetHost.info(id) ?: return cancelWidget()
        val (cols, rows) = info.sizeRules().defaultSpans(widgetGrid())
        viewModel.addWidget(HomeWidget(id, cols, rows, info.provider, widgetHost.userSerial(info)), replacing)
        replacing?.let(widgetHost::delete)
        adding = null
        replacing = null
    }

    private fun cancelWidget() {
        adding?.let(widgetHost::delete)
        if (adding != null) Toast.makeText(this, R.string.widget_add_failed, Toast.LENGTH_SHORT).show()
        adding = null
        replacing = null
    }

    private fun launch(item: LensItem, bounds: Rect) {
        val root = window.decorView
        val location = IntArray(2).also(root::getLocationOnScreen)
        val left = bounds.left.roundToInt()
        val top = bounds.top.roundToInt()
        val width = bounds.width.roundToInt().coerceAtLeast(1)
        val height = bounds.height.roundToInt().coerceAtLeast(1)
        val screenBounds = android.graphics.Rect(
            left + location[0],
            top + location[1],
            left + location[0] + width,
            top + location[1] + height,
        )
        val options = ActivityOptions.makeClipRevealAnimation(root, left, top, width, height).toBundle()
        gated(item.key) { viewModel.launch(item.key, screenBounds, options) }
    }

    /**
     * Opens Settings from the indicator as the lens would: as Lens Launcher's own app entry, in its own task, through
     * the gate in case Lens Launcher itself is locked, and counted as opening it.
     */
    private fun openSettings() {
        val key = viewModel.uiState.value.entries.keys.firstOrNull {
            it.packageName == packageName && it.className == SettingsActivity::class.java.name
        }
        if (key != null) {
            gated(key) { viewModel.launch(key, null, null) }
        } else {
            startActivity(Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /**
     * Opens the Google app, whose home is the Discover feed: through the gate in case it's locked, and counted as
     * opening it. It opens as any app does: Android ignores a launcher's own animation for another app's task, so it
     * can't slide in from the left as a page would.
     */
    private fun openGoogle() {
        val key = viewModel.uiState.value.googleKey ?: return
        gated(key) { viewModel.launch(key, null, null) }
    }

    /** Opens [key] from search, once the gate lets it. @return whether it opened */
    private suspend fun openFromSearch(key: AppKey): Boolean {
        val entry = viewModel.uiState.value.entries[key]
        if (entry != null && entry.locked && !gate.mayOpen(key, entry.app.label, locked = true)) return false
        viewModel.launch(key, null, null)
        return true
    }

    /** Typing on a keyboard on home starts a search with what's typed, where search is on. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val char = event.unicodeChar
        val typed = char != 0 && !Character.isISOControl(char) && !Character.isWhitespace(char)
        if (typed && search == null && viewModel.uiState.value.search) {
            search = String(Character.toChars(char))
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    /** Runs [action], which opens [key], once the gate lets it: at once unless the app is locked. */
    private fun gated(key: AppKey, action: () -> Unit) {
        val entry = viewModel.uiState.value.entries[key]
        if (entry == null || !entry.locked) {
            action()
        } else {
            lifecycleScope.launch { if (gate.mayOpen(key, entry.app.label, locked = true)) action() }
        }
    }
}

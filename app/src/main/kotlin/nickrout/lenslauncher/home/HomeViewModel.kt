package nickrout.lenslauncher.home

import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nickrout.lenslauncher.data.apps.AppEntry
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.apps.AppRepository
import nickrout.lenslauncher.data.apps.CustomIcons
import nickrout.lenslauncher.data.apps.Folder
import nickrout.lenslauncher.data.apps.HomeNode
import nickrout.lenslauncher.data.apps.IconChange
import nickrout.lenslauncher.data.launcher.AppLauncher
import nickrout.lenslauncher.data.launcher.AppShortcut
import nickrout.lenslauncher.data.launcher.AppShortcuts
import nickrout.lenslauncher.data.notifications.NotificationBadges
import nickrout.lenslauncher.data.notifications.badgeKey
import nickrout.lenslauncher.data.pro.ProRepository
import nickrout.lenslauncher.data.pro.isPro
import nickrout.lenslauncher.data.settings.GroupingType
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.data.settings.SettingsRepository
import nickrout.lenslauncher.data.widgets.HomeWidget
import nickrout.lenslauncher.data.widgets.WidgetRepository
import nickrout.lenslauncher.lens.LensItem
import nickrout.lenslauncher.lens.LensType
import nickrout.lenslauncher.lens.NotificationIndicator

data class HomeUiState(
    val loading: Boolean = true,
    val items: List<LensItem> = emptyList(),
    val settings: LauncherSettings = LauncherSettings(),
    /** Every app by key, for its menu and the Customize sheet. */
    val entries: Map<AppKey, AppEntry> = emptyMap(),
    /** Holding on an app in the lens opens its menu: it's on, and Pro is owned. */
    val appMenu: Boolean = false,
    /** Home has a widgets page beside the lens, and an indicator to choose it: it's on, and Pro is owned. */
    val widgetsPage: Boolean = false,
    val widgets: List<HomeWidget> = emptyList(),
    /** What search looks through: every app, hidden ones too, in the lens's order. */
    val searchItems: List<LensItem> = items,
    /** A search button beside the page indicator: it's on, and Pro is owned. */
    val searchButton: Boolean = false,
    /** A settings button after it: it's on, and Pro is owned. */
    val settingsButton: Boolean = false,
    /** A Google button before the pages: it's on, Pro is owned, and the Google app is installed. */
    val googleButton: Boolean = false,
    /** Swiping up with two fingers on home opens search: it's on, and Pro is owned. */
    val swipeUpToSearch: Boolean = false,
    /** Swiping down with two fingers on home opens the notifications: it's on, and Pro is owned. */
    val swipeDownForNotifications: Boolean = false,
    /** Swiping right with two fingers on the lens opens Google: it's on, Pro is owned, and the Google app is installed. */
    val swipeRightForGoogle: Boolean = false,
    /** The Google app, which the Google button and swipe open, or null if it isn't installed. */
    val googleKey: AppKey? = null,
    /** How the lens moves icons: the chosen type with Pro, otherwise the full-screen lens. */
    val lensType: LensType = LensType.FULL_SCREEN,
    /** What apps with notifications show: dots once they're on, numbers only with Pro. */
    val notificationIndicator: NotificationIndicator = NotificationIndicator.NONE,
    /** The user's folders while apps are grouped by them (which needs Pro), for Move to folder; otherwise null. */
    val folders: List<Folder>? = null,
) {
    /** Search can be opened at all, and so typing on a keyboard opens it too. */
    val search: Boolean get() = searchButton || swipeUpToSearch

    /** The indicator below the lens shows: it has pages to choose, or a Google, search or settings button. */
    val indicator: Boolean get() = widgetsPage || googleButton || searchButton || settingsButton
}

sealed interface HomeEvent {
    data object AppNotFound : HomeEvent
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val appRepository: AppRepository,
    settingsRepository: SettingsRepository,
    private val appLauncher: AppLauncher,
    private val clock: Clock,
    pro: ProRepository,
    private val appShortcuts: AppShortcuts,
    private val customIcons: CustomIcons,
    private val widgetRepository: WidgetRepository,
    private val groupLabels: GroupLabels,
    notificationBadges: NotificationBadges,
) : ViewModel() {

    private val settings = settingsRepository.settings

    init {
        // Home may start before Settings ever does, so it checks for Pro purchases itself.
        pro.refresh()
    }

    val uiState: StateFlow<HomeUiState> = combine(
        appRepository.apps,
        appRepository.homeNodes,
        settings,
        pro.state,
        combine(widgetRepository.widgets, appRepository.folders, notificationBadges.counts, ::Triple),
    ) { apps, nodes, settings, proState, (widgets, folders, badges) ->
        // The grouped lens follows the apps; skip the moment one has arrived and not yet the other.
        if ((apps == null) != (nodes == null)) return@combine null
        val now = clock.millis()
        val indicator = when {
            !settings.notificationDots -> NotificationIndicator.NONE
            settings.notificationCounts && proState.isPro -> NotificationIndicator.NUMBERS
            else -> NotificationIndicator.DOTS
        }

        // Without dots, apps carry no counts, so nothing on the lens changes as notifications come and go.
        fun AppEntry.toItem() = LensItem(
            app.key,
            app.label,
            app.icon,
            isNew(now),
            notifications = if (indicator == NotificationIndicator.NONE) 0 else badges[app.key.badgeKey] ?: 0,
        )
        val google = GoogleApp.keyIn(apps.orEmpty())
        HomeUiState(
            loading = nodes == null,
            items = nodes.orEmpty().map { node ->
                when (node) {
                    is HomeNode.App -> node.entry.toItem()

                    is HomeNode.Group -> {
                        val children = node.apps.map { it.toItem() }
                        LensItem(
                            key = children.first().key,
                            label = groupLabels.labelFor(node.key),
                            icon = children.first().icon,
                            isNew = children.any { it.isNew },
                            children = children,
                            notifications = children.sumOf { it.notifications },
                        )
                    }
                }
            },
            searchItems = apps.orEmpty().map { it.toItem() },
            settings = settings,
            entries = apps.orEmpty().associateBy { it.app.key },
            appMenu = settings.lensAppMenu && proState.isPro,
            widgetsPage = settings.widgetsPage && proState.isPro,
            widgets = widgets,
            searchButton = settings.searchButton && proState.isPro,
            settingsButton = settings.settingsButton && proState.isPro,
            swipeUpToSearch = settings.swipeUpToSearch && proState.isPro,
            swipeDownForNotifications = settings.swipeDownForNotifications && proState.isPro,
            googleKey = google,
            googleButton = settings.googleButton && proState.isPro && google != null,
            swipeRightForGoogle = settings.swipeRightForGoogle && proState.isPro && google != null,
            notificationIndicator = indicator,
            lensType = settings.lensType.takeIf { proState.isPro } ?: LensType.FULL_SCREEN,
            folders = folders.takeIf { settings.grouping == GroupingType.FOLDERS && proState.isPro },
        )
    }.filterNotNull().stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HomeUiState())

    private val _events = Channel<HomeEvent>(Channel.BUFFERED)
    val events: Flow<HomeEvent> = _events.receiveAsFlow()

    fun launch(key: AppKey, sourceBounds: Rect?, options: Bundle?) {
        if (appLauncher.launch(key, sourceBounds, options)) {
            viewModelScope.launch { appRepository.recordLaunch(key) }
        } else {
            _events.trySend(HomeEvent.AppNotFound)
        }
    }

    /** [key]'s shortcuts for its menu. */
    suspend fun shortcuts(key: AppKey): List<AppShortcut> = appShortcuts.shortcutsFor(key)

    fun startShortcut(shortcut: AppShortcut) {
        if (!appShortcuts.start(shortcut)) _events.trySend(HomeEvent.AppNotFound)
    }

    fun openAppInfo(key: AppKey) = appLauncher.openAppInfo(key)

    fun hide(key: AppKey) {
        viewModelScope.launch { appRepository.setHidden(key, true) }
    }

    fun show(key: AppKey) {
        viewModelScope.launch { appRepository.setHidden(key, false) }
    }

    fun uninstall(key: AppKey) = appLauncher.uninstall(key)

    fun moveToFolder(key: AppKey, folderId: Long?) {
        viewModelScope.launch { appRepository.moveToFolder(key, folderId) }
    }

    /** Adds a folder called [name] and moves [key] into it. */
    fun moveToNewFolder(key: AppKey, name: String) {
        viewModelScope.launch { appRepository.moveToFolder(key, appRepository.createFolder(name)) }
    }

    fun setLocked(key: AppKey, locked: Boolean) {
        viewModelScope.launch { appRepository.setLocked(key, locked) }
    }

    suspend fun customize(key: AppKey, label: String?, icon: IconChange): Boolean =
        appRepository.customize(key, label, icon)

    /** App [key]'s icon at [sizePx], for the lens to draw it magnified. */
    suspend fun renderIcon(key: AppKey, sizePx: Int): Bitmap? = appRepository.renderIcon(key, sizePx)

    suspend fun previewIcon(source: Uri, sizePx: Int): Bitmap? =
        customIcons.preview(source, settings.first().iconShape, sizePx)

    /** Adds [widget] to the widgets page, in place of the widget [replacing] if given. */
    fun addWidget(widget: HomeWidget, replacing: Int? = null) {
        viewModelScope.launch {
            if (replacing != null) widgetRepository.replace(replacing, widget) else widgetRepository.add(widget)
        }
    }

    fun resizeWidget(id: Int, colSpan: Int, rowSpan: Int) {
        viewModelScope.launch { widgetRepository.resize(id, colSpan, rowSpan) }
    }

    fun reorderWidgets(ids: List<Int>) {
        viewModelScope.launch { widgetRepository.reorder(ids) }
    }

    fun removeWidget(id: Int) {
        viewModelScope.launch { widgetRepository.remove(id) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

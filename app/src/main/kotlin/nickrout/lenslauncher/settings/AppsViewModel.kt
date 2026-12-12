package nickrout.lenslauncher.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nickrout.lenslauncher.data.apps.AppEntry
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.apps.AppRepository
import nickrout.lenslauncher.data.launcher.AppLauncher
import nickrout.lenslauncher.data.launcher.AppShortcut
import nickrout.lenslauncher.data.launcher.AppShortcuts
import nickrout.lenslauncher.data.pro.ProRepository
import nickrout.lenslauncher.data.pro.isPro
import nickrout.lenslauncher.data.settings.SettingsRepository
import nickrout.lenslauncher.data.settings.SortType

data class AppsUiState(
    val loading: Boolean = true,
    val query: String = "",
    val apps: List<AppEntry> = emptyList(),
    val hiddenCount: Int = 0,
    val sortType: SortType = SortType.LABEL_ASCENDING,
    /** Whether the custom order is offered at all: it's Pro, so not before Pro is on sale. */
    val customOrderOffered: Boolean = false,
    /** Whether the custom order needs Pro, which isn't owned. */
    val customOrderLocked: Boolean = true,
) {
    /** Apps can be dragged into order: the custom order is on and the whole list is showing. */
    val reorderable: Boolean get() = sortType == SortType.CUSTOM && query.isBlank()
}

@HiltViewModel
class AppsViewModel @Inject constructor(
    private val appRepository: AppRepository,
    private val settingsRepository: SettingsRepository,
    private val appLauncher: AppLauncher,
    private val pro: ProRepository,
    private val appShortcuts: AppShortcuts,
) : ViewModel() {

    private val query = MutableStateFlow("")

    val uiState: StateFlow<AppsUiState> = combine(
        appRepository.apps,
        settingsRepository.settings,
        query,
        pro.state,
    ) { apps, settings, query, proState ->
        val all = apps.orEmpty()
        val locked = !proState.isPro
        AppsUiState(
            loading = apps == null,
            query = query,
            apps = if (query.isBlank()) all else all.filter { it.app.label.contains(query.trim(), ignoreCase = true) },
            hiddenCount = all.count { it.hidden },
            // Without Pro the custom order isn't applied (apps sort by name), so that's what the chip shows.
            sortType = if (settings.sortType == SortType.CUSTOM &&
                locked
            ) {
                SortType.LABEL_ASCENDING
            } else {
                settings.sortType
            },
            customOrderOffered = pro.offered,
            customOrderLocked = locked,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppsUiState())

    fun setQuery(value: String) {
        query.value = value
    }

    fun setVisible(key: AppKey, visible: Boolean) {
        viewModelScope.launch { appRepository.setHidden(key, !visible) }
    }

    fun showAll() {
        viewModelScope.launch { appRepository.unhideAll() }
    }

    fun setSortType(sortType: SortType) {
        viewModelScope.launch {
            // The first time, the custom order starts as the order on screen, so nothing jumps.
            val apps = appRepository.apps.value.orEmpty()
            if (sortType == SortType.CUSTOM && apps.none { it.position != null }) {
                appRepository.setOrder(apps.map { it.app.key })
            }
            settingsRepository.update { it.copy(sortType = sortType) }
        }
    }

    /** Stores [keys] as the custom order, first to last. */
    fun setOrder(keys: List<AppKey>) {
        viewModelScope.launch { appRepository.setOrder(keys) }
    }

    /** [key]'s shortcuts for its menu; none unless Lens is the home app. */
    suspend fun shortcuts(key: AppKey): List<AppShortcut> = appShortcuts.shortcutsFor(key)

    fun startShortcut(shortcut: AppShortcut) = appShortcuts.start(shortcut)

    fun openAppInfo(key: AppKey) = appLauncher.openAppInfo(key)

    fun uninstall(key: AppKey) = appLauncher.uninstall(key)
}

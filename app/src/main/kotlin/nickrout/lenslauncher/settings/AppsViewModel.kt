package nickrout.lenslauncher.settings

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nickrout.lenslauncher.data.apps.AppEntry
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.apps.AppRepository
import nickrout.lenslauncher.data.apps.CustomIcons
import nickrout.lenslauncher.data.apps.IconChange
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
    /** Whether Pro features (the custom order, customizing apps) are offered at all: not before Pro is on sale. */
    val proOffered: Boolean = false,
    /** Whether Pro features need Pro, which isn't owned. */
    val proLocked: Boolean = true,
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
    private val customIcons: CustomIcons,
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
            proOffered = pro.offered,
            proLocked = locked,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppsUiState())

    fun setQuery(value: String) {
        query.value = value
    }

    fun setVisible(key: AppKey, visible: Boolean) {
        viewModelScope.launch { appRepository.setHidden(key, !visible) }
    }

    fun setLocked(key: AppKey, locked: Boolean) {
        viewModelScope.launch { appRepository.setLocked(key, locked) }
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

    /** [key]'s shortcuts for its menu; none unless Lens Launcher is the home app. */
    suspend fun shortcuts(key: AppKey): List<AppShortcut> = appShortcuts.shortcutsFor(key)

    fun startShortcut(shortcut: AppShortcut) = appShortcuts.start(shortcut)

    /** Renames [key] and applies [icon]. @return false if a chosen image couldn't be read */
    suspend fun customize(key: AppKey, label: String?, icon: IconChange): Boolean =
        appRepository.customize(key, label, icon)

    /** [source] as an icon in the current shape, to preview before saving. */
    suspend fun previewIcon(source: Uri, sizePx: Int): Bitmap? =
        customIcons.preview(source, settingsRepository.settings.first().iconShape, sizePx)

    /** Opens [key], counting it as opened as the home grid does. @return false if it couldn't be opened */
    fun open(key: AppKey): Boolean = appLauncher.launch(key, null, null).also { opened ->
        if (opened) viewModelScope.launch { appRepository.recordLaunch(key) }
    }

    fun openAppInfo(key: AppKey) = appLauncher.openAppInfo(key)

    fun uninstall(key: AppKey) = appLauncher.uninstall(key)
}

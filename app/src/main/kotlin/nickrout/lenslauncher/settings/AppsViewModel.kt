package nickrout.lenslauncher.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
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
import nickrout.lenslauncher.data.settings.SettingsRepository
import nickrout.lenslauncher.data.settings.SortType
import javax.inject.Inject

data class AppsUiState(
    val loading: Boolean = true,
    val query: String = "",
    val apps: List<AppEntry> = emptyList(),
    val hiddenCount: Int = 0,
    val sortType: SortType = SortType.LABEL_ASCENDING,
)

@HiltViewModel
class AppsViewModel @Inject constructor(
    private val appRepository: AppRepository,
    private val settingsRepository: SettingsRepository,
    private val appLauncher: AppLauncher,
) : ViewModel() {

    private val query = MutableStateFlow("")

    val uiState: StateFlow<AppsUiState> = combine(
        appRepository.apps,
        settingsRepository.settings,
        query,
    ) { apps, settings, query ->
        val all = apps.orEmpty()
        AppsUiState(
            loading = apps == null,
            query = query,
            apps = if (query.isBlank()) all else all.filter { it.app.label.contains(query.trim(), ignoreCase = true) },
            hiddenCount = all.count { it.hidden },
            sortType = settings.sortType,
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
        viewModelScope.launch { settingsRepository.update { it.copy(sortType = sortType) } }
    }

    fun openAppInfo(key: AppKey) = appLauncher.openAppInfo(key)

    fun uninstall(key: AppKey) = appLauncher.uninstall(key)
}

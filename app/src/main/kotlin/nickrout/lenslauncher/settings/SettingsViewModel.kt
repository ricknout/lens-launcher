package nickrout.lenslauncher.settings

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nickrout.lenslauncher.data.apps.AppRepository
import nickrout.lenslauncher.data.iconpack.IconPackInfo
import nickrout.lenslauncher.data.iconpack.IconPackRepository
import nickrout.lenslauncher.data.launcher.HomeRole
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.data.settings.SettingsRepository
import nickrout.lenslauncher.home.GoogleApp

/** Backs the preference screens: home, lens, appearance and feedback. */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val homeRole: HomeRole,
    private val iconPackRepository: IconPackRepository,
    appRepository: AppRepository,
    previewDensity: LensPreviewDensity = LensPreviewDensity(),
) : ViewModel() {

    /** Null until the stored settings are read, so screens never flash defaults. */
    val settings: StateFlow<LauncherSettings?> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * How many items home's lens shows, groups counting once, so the lens preview can match its density. The store
     * screenshots set it through [LensPreviewDensity].
     */
    val homeItemCount: StateFlow<Int?> = combine(appRepository.homeNodes, previewDensity.homeItemCount) { nodes, set ->
        set ?: nodes?.size
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Whether the Google app is installed, for home's Google button and swipe. Assumed so until apps are listed. */
    val googleAvailable: StateFlow<Boolean> = appRepository.apps
        .map { apps -> apps == null || GoogleApp.keyIn(apps) != null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    private val iconPackRefresh = MutableSharedFlow<Unit>(replay = 1).apply { tryEmit(Unit) }

    /** Installed icon packs, their icons in the current shape. Null until first listed. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val iconPacks: StateFlow<List<IconPackInfo>?> = combine(
        repository.settings.map { it.iconShape }.distinctUntilChanged(),
        iconPackRefresh,
    ) { shape, _ -> shape }
        .mapLatest { iconPackRepository.availablePacks(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _isDefaultHome = MutableStateFlow(homeRole.isDefaultHome())
    val isDefaultHome: StateFlow<Boolean> = _isDefaultHome.asStateFlow()

    fun update(transform: (LauncherSettings) -> LauncherSettings) {
        viewModelScope.launch { repository.update(transform) }
    }

    fun resetLens() = update { it.withDefaultLens() }

    fun resetAppearance() = update { it.withDefaultAppearance() }

    fun resetHome() = update { it.withDefaultHome() }

    fun resetFeedback() = update { it.withDefaultFeedback() }

    /** Call when returning to the app, as the default home can change in system settings. */
    fun refreshDefaultHome() {
        _isDefaultHome.value = homeRole.isDefaultHome()
    }

    /** Call when returning to the app, as icon packs may have been installed or removed meanwhile. */
    fun refreshIconPacks() {
        iconPackRefresh.tryEmit(Unit)
    }

    fun homeRoleRequestIntent(): Intent = homeRole.requestIntent()
}

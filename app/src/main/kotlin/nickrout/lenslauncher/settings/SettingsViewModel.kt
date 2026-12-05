package nickrout.lenslauncher.settings

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nickrout.lenslauncher.data.launcher.HomeRole
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.data.settings.SettingsRepository

/** Backs the preference screens: home, lens, appearance and feedback. */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val homeRole: HomeRole,
) : ViewModel() {

    /** Null until the stored settings are read, so screens never flash defaults. */
    val settings: StateFlow<LauncherSettings?> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _isDefaultHome = MutableStateFlow(homeRole.isDefaultHome())
    val isDefaultHome: StateFlow<Boolean> = _isDefaultHome.asStateFlow()

    fun update(transform: (LauncherSettings) -> LauncherSettings) {
        viewModelScope.launch { repository.update(transform) }
    }

    fun resetLens() = update { it.withDefaultLens() }

    fun resetAppearance() = update {
        val d = LauncherSettings()
        it.copy(
            themeMode = d.themeMode,
            background = d.background,
            backgroundColor = d.backgroundColor,
            highlightColor = d.highlightColor,
            iconShape = d.iconShape,
        )
    }

    fun resetFeedback() = update {
        val d = LauncherSettings()
        it.copy(
            hapticOnHover = d.hapticOnHover,
            hapticOnLaunch = d.hapticOnLaunch,
            showNameOnHover = d.showNameOnHover,
            showNewAppTag = d.showNewAppTag,
            showTouchSelection = d.showTouchSelection,
        )
    }

    /** Call when returning to the app, as the default home can change in system settings. */
    fun refreshDefaultHome() {
        _isDefaultHome.value = homeRole.isDefaultHome()
    }

    fun homeRoleRequestIntent(): Intent = homeRole.requestIntent()
}

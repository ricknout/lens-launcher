package nickrout.lenslauncher.home

import android.graphics.Rect
import android.os.Bundle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.apps.AppRepository
import nickrout.lenslauncher.data.launcher.AppLauncher
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.data.settings.SettingsRepository
import nickrout.lenslauncher.lens.LensItem
import java.time.Clock
import javax.inject.Inject

data class HomeUiState(
    val loading: Boolean = true,
    val items: List<LensItem> = emptyList(),
    val settings: LauncherSettings = LauncherSettings(),
)

sealed interface HomeEvent {
    data object AppNotFound : HomeEvent
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val appRepository: AppRepository,
    settingsRepository: SettingsRepository,
    private val appLauncher: AppLauncher,
    private val clock: Clock,
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(appRepository.apps, settingsRepository.settings) { apps, settings ->
        val now = clock.millis()
        HomeUiState(
            loading = apps == null,
            items = apps.orEmpty()
                .filterNot { it.hidden }
                .map { LensItem(it.app.key, it.app.label, it.app.icon, it.isNew(now)) },
            settings = settings,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HomeUiState())

    private val _events = Channel<HomeEvent>(Channel.BUFFERED)
    val events: Flow<HomeEvent> = _events.receiveAsFlow()

    fun launch(key: AppKey, sourceBounds: Rect?, options: Bundle?) {
        if (appLauncher.launch(key, sourceBounds, options)) {
            viewModelScope.launch { appRepository.recordLaunch(key) }
        } else {
            _events.trySend(HomeEvent.AppNotFound)
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

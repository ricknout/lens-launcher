package nickrout.lenslauncher.settings.pro

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nickrout.lenslauncher.data.pro.ProEvent
import nickrout.lenslauncher.data.pro.ProPrompt
import nickrout.lenslauncher.data.pro.ProRepository
import nickrout.lenslauncher.data.pro.ProState
import nickrout.lenslauncher.pro.DebugProRepository

/** What the Pro screen, sheet and prompt show. */
data class ProUiState(
    val state: ProState = ProState.UNKNOWN,
    val price: String? = null,
    val purchasable: Boolean = false,
    /** Whether "Not now" on the settings home prompt was chosen recently. */
    val promptSnoozed: Boolean = true,
)

@HiltViewModel
class ProViewModel @Inject constructor(private val repository: ProRepository, private val prompt: ProPrompt) :
    ViewModel() {

    /** False in release builds before Pro is on sale: then nothing mentions Pro. */
    val offered: Boolean = repository.offered

    val uiState: StateFlow<ProUiState> = combine(
        repository.state,
        repository.price,
        repository.purchasable,
        prompt.snoozed,
    ) { state, price, purchasable, snoozed -> ProUiState(state, price, purchasable, snoozed) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProUiState())

    val events: Flow<ProEvent> = repository.events

    /** The debug build's Pro switch, or null in release builds. */
    val debug: DebugProRepository? = repository as? DebugProRepository

    fun refresh() = repository.refresh()

    fun purchase(activity: Activity) = repository.purchase(activity)

    fun restore() = repository.restore()

    fun snoozePrompt() {
        viewModelScope.launch { prompt.snooze() }
    }
}

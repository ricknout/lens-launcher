package nickrout.lenslauncher.pro

import android.app.Activity
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import java.text.NumberFormat
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nickrout.lenslauncher.data.di.ApplicationScope
import nickrout.lenslauncher.data.pro.ProEvent
import nickrout.lenslauncher.data.pro.ProRepository
import nickrout.lenslauncher.data.pro.ProState
import nickrout.lenslauncher.data.pro.ProStore

/**
 * Pro for debug builds: "buying" it unlocks it at once, and the switch in About turns it on and off, so every Pro
 * screen can be tried without Google Play. The price is a stand-in in the device's currency.
 */
@Singleton
class DebugProRepository @Inject constructor(
    @ProStore private val dataStore: DataStore<Preferences>,
    @ApplicationScope private val scope: CoroutineScope,
) : ProRepository {

    override val offered: Boolean = true

    override val state: StateFlow<ProState> = dataStore.data
        .map { if (it[DEBUG_PRO] == true) ProState.PRO else ProState.FREE }
        .stateIn(scope, SharingStarted.Eagerly, ProState.UNKNOWN)

    override val price: StateFlow<String?> = MutableStateFlow(NumberFormat.getCurrencyInstance().format(STAND_IN_PRICE))

    override val purchasable: StateFlow<Boolean> = MutableStateFlow(true)

    private val _events = MutableSharedFlow<ProEvent>(extraBufferCapacity = 1)
    override val events: Flow<ProEvent> = _events.asSharedFlow()

    override fun refresh() = Unit

    override fun purchase(activity: Activity) = setPro(true)

    override fun restore() {
        _events.tryEmit(if (state.value == ProState.PRO) ProEvent.RESTORED else ProEvent.NOTHING_TO_RESTORE)
    }

    fun setPro(pro: Boolean) {
        scope.launch { dataStore.edit { it[DEBUG_PRO] = pro } }
    }

    private companion object {
        val DEBUG_PRO = booleanPreferencesKey("debug_pro")
        const val STAND_IN_PRICE = 4.99
    }
}

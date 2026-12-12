package nickrout.lenslauncher.data.pro

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import java.time.Clock
import java.time.Duration
import javax.inject.Inject
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * The DataStore for Pro's own state: the cached purchase, the prompt's snooze and the debug switch. It's kept out
 * of the settings file so Android's backup never carries a purchase to another account's device.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ProStore

/** When the Pro prompt on the settings home may show again after "Not now". */
@Singleton
class ProPrompt @Inject constructor(@ProStore private val dataStore: DataStore<Preferences>, private val clock: Clock) {

    /** Whether "Not now" was chosen within the last [SNOOZE]. */
    val snoozed: Flow<Boolean> = dataStore.data
        .map { (it[SNOOZED_UNTIL] ?: 0L) > clock.millis() }
        .distinctUntilChanged()

    suspend fun snooze() {
        dataStore.edit { it[SNOOZED_UNTIL] = clock.millis() + SNOOZE.toMillis() }
    }

    private companion object {
        val SNOOZED_UNTIL = longPreferencesKey("prompt_snoozed_until")
        val SNOOZE: Duration = Duration.ofDays(30)
    }
}

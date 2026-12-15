package nickrout.lenslauncher.billing

import android.app.Activity
import android.content.Context
import android.os.Looper
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import nickrout.lenslauncher.data.pro.ProEvent
import nickrout.lenslauncher.data.pro.ProState
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf

/**
 * Lens Launcher on a device without the Play Store, as on an emulator image without Play or a de-Googled phone:
 * Robolectric has no Play Store either, so the real billing client can't connect. Pro must settle as free, can't be
 * bought, and restoring or buying says it failed rather than hanging or crashing.
 */
@RunWith(AndroidJUnit4::class)
class NoPlayStoreTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val store = PreferenceDataStoreFactory.create(scope = scope) {
        File(context.filesDir, "no_play_store_test.preferences_pb")
    }
    private val events = mutableListOf<ProEvent>()

    @After fun tearDown() = scope.cancel()

    /** Runs the main looper, where the billing client calls back, until [done] or five seconds pass. */
    private fun awaitUntil(done: () -> Boolean) {
        val until = System.currentTimeMillis() + TIMEOUT_MS
        while (!done() && System.currentTimeMillis() < until) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(POLL_MS)
        }
        assertThat(done()).isTrue()
    }

    private fun repository() = PlayProRepository(context, store, scope).also { repository ->
        scope.launch { repository.events.collect { synchronized(events) { events += it } } }
    }

    @Test
    fun withoutPlay_proIsFree_andCantBeBought() {
        val repository = repository()
        awaitUntil { repository.state.value != ProState.UNKNOWN }
        assertThat(repository.state.value).isEqualTo(ProState.FREE)
        assertThat(repository.purchasable.value).isFalse()
        assertThat(repository.price.value).isNull()
    }

    @Test
    fun withoutPlay_restoreAndPurchaseSayTheyFailed() {
        val repository = repository()
        awaitUntil { repository.state.value != ProState.UNKNOWN }
        repository.restore()
        awaitUntil { synchronized(events) { ProEvent.RESTORE_FAILED in events } }
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        repository.purchase(activity)
        awaitUntil { synchronized(events) { ProEvent.PURCHASE_FAILED in events } }
        assertThat(repository.state.value).isEqualTo(ProState.FREE)
    }

    private companion object {
        const val TIMEOUT_MS = 5_000L
        const val POLL_MS = 10L
    }
}

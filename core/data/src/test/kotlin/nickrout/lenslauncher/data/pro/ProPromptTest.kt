package nickrout.lenslauncher.data.pro

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.google.common.truth.Truth.assertThat
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class ProPromptTest {

    @get:Rule val tmp = TemporaryFolder()

    private val testScope = TestScope(UnconfinedTestDispatcher())
    private val dataStore = PreferenceDataStoreFactory.create(scope = testScope.backgroundScope) {
        tmp.newFile("pro.preferences_pb").also { it.delete() }
    }
    private val start = Instant.parse("2026-12-01T00:00:00Z")

    private fun promptAt(instant: Instant) = ProPrompt(dataStore, Clock.fixed(instant, ZoneOffset.UTC))

    @Test
    fun notSnoozed_untilNotNow() = testScope.runTest {
        assertThat(promptAt(start).snoozed.first()).isFalse()
    }

    @Test
    fun notNow_snoozesForThirtyDays() = testScope.runTest {
        promptAt(start).snooze()
        assertThat(promptAt(start + Duration.ofDays(29)).snoozed.first()).isTrue()
        assertThat(promptAt(start + Duration.ofDays(30).plusMinutes(1)).snoozed.first()).isFalse()
    }
}

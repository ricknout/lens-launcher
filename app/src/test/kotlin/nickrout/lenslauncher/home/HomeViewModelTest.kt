package nickrout.lenslauncher.home

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import nickrout.lenslauncher.FakeAppLauncher
import nickrout.lenslauncher.FakeAppRepository
import nickrout.lenslauncher.FakeSettingsRepository
import nickrout.lenslauncher.data.apps.AppEntry
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.fakeApp
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class HomeViewModelTest {

    private val now = 100 * LauncherSettings.NEW_APP_DURATION_MS
    private val clock = Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC)
    private val repository = FakeAppRepository()
    private val settings = FakeSettingsRepository()
    private val launcher = FakeAppLauncher()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = HomeViewModel(repository, settings, launcher, clock)

    @Test
    fun loading_untilAppsArrive() = runTest {
        val vm = viewModel()
        vm.uiState.test {
            assertThat(awaitItem().loading).isTrue()
            repository.apps.value = listOf(AppEntry(fakeApp(1)))
            val ready = awaitItem()
            assertThat(ready.loading).isFalse()
            assertThat(ready.items).hasSize(1)
        }
    }

    @Test
    fun hiddenApps_areExcluded_andNewAppsFlagged() = runTest {
        repository.apps.value = listOf(
            AppEntry(fakeApp(1, "Visible")),
            AppEntry(fakeApp(2, "Hidden"), hidden = true),
            AppEntry(fakeApp(3, "Fresh", installTime = now - 1000)),
        )
        val vm = viewModel()
        vm.uiState.test {
            val items = expectMostRecentItem().items
            assertThat(items.map { it.label }).containsExactly("Visible", "Fresh").inOrder()
            assertThat(items.single { it.label == "Fresh" }.isNew).isTrue()
            assertThat(items.single { it.label == "Visible" }.isNew).isFalse()
        }
    }

    @Test
    fun launch_success_recordsOpen() = runTest {
        val app = fakeApp(1)
        repository.apps.value = listOf(AppEntry(app))
        viewModel().launch(app.key, null, null)
        assertThat(launcher.launched.map { it.first }).containsExactly(app.key)
        assertThat(repository.launches).containsExactly(app.key)
    }

    @Test
    fun launch_failure_emitsAppNotFound() = runTest {
        launcher.succeeds = false
        val vm = viewModel()
        vm.events.test {
            vm.launch(fakeApp(1).key, null, null)
            assertThat(awaitItem()).isEqualTo(HomeEvent.AppNotFound)
        }
        assertThat(repository.launches).isEmpty()
    }
}

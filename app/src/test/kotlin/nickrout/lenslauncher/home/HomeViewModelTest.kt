package nickrout.lenslauncher.home

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import nickrout.lenslauncher.FakeAppLauncher
import nickrout.lenslauncher.FakeAppRepository
import nickrout.lenslauncher.FakeAppShortcuts
import nickrout.lenslauncher.FakeCustomIcons
import nickrout.lenslauncher.FakeProRepository
import nickrout.lenslauncher.FakeSettingsRepository
import nickrout.lenslauncher.FakeWidgetRepository
import nickrout.lenslauncher.data.apps.AppEntry
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.notifications.BadgeNotification
import nickrout.lenslauncher.data.notifications.NotificationBadges
import nickrout.lenslauncher.data.notifications.badgeKey
import nickrout.lenslauncher.data.pro.ProState
import nickrout.lenslauncher.data.settings.GroupingType
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.fakeApp
import nickrout.lenslauncher.fakeWidget
import nickrout.lenslauncher.lens.LensType
import nickrout.lenslauncher.lens.NotificationIndicator
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class HomeViewModelTest {

    private val now = 100 * LauncherSettings.NEW_APP_DURATION_MS
    private val clock = Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC)
    private val repository = FakeAppRepository()
    private val settings = FakeSettingsRepository()
    private val launcher = FakeAppLauncher()
    private val pro = FakeProRepository()
    private val widgets = FakeWidgetRepository(listOf(fakeWidget(1)))
    private val badges = NotificationBadges()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = HomeViewModel(
        repository,
        settings,
        launcher,
        clock,
        pro,
        FakeAppShortcuts(),
        FakeCustomIcons(),
        widgets,
        GroupLabels(ApplicationProvider.getApplicationContext()),
        badges,
    )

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

    @Test
    fun appMenu_onlyWithPro_andTheSettingOn() = runTest {
        val vm = viewModel()
        vm.uiState.test {
            assertThat(expectMostRecentItem().appMenu).isFalse()
            pro.state.value = ProState.PRO
            assertThat(awaitItem().appMenu).isTrue()
            settings.update { it.copy(lensAppMenu = false) }
            assertThat(awaitItem().appMenu).isFalse()
        }
    }

    private fun notification(app: Int, number: Int = 0) = BadgeNotification(
        key = fakeApp(app).key.badgeKey,
        canShowBadge = true,
        isGroupSummary = false,
        isOngoing = false,
        channelId = "messages",
        hasContent = true,
        number = number,
    )

    @Test
    fun notifications_showOnlyOnceDotsAreOn_andNumbersOnlyWithPro() = runTest {
        repository.apps.value = listOf(AppEntry(fakeApp(1)), AppEntry(fakeApp(2)))
        badges.update(listOf(notification(1, number = 3), notification(1)))
        val vm = viewModel()
        vm.uiState.test {
            val off = expectMostRecentItem()
            assertThat(off.notificationIndicator).isEqualTo(NotificationIndicator.NONE)
            assertThat(off.items.map { it.notifications }).containsExactly(0, 0)
            settings.update { it.copy(notificationDots = true, notificationCounts = true) }
            val dots = awaitItem()
            assertThat(dots.notificationIndicator).isEqualTo(NotificationIndicator.DOTS)
            assertThat(dots.items.map { it.notifications }).containsExactly(4, 0).inOrder()
            pro.state.value = ProState.PRO
            assertThat(awaitItem().notificationIndicator).isEqualTo(NotificationIndicator.NUMBERS)
            badges.clear()
            assertThat(awaitItem().items.map { it.notifications }).containsExactly(0, 0)
        }
    }

    @Test
    fun bubbleLens_onlyWithPro() = runTest {
        val vm = viewModel()
        vm.uiState.test {
            assertThat(expectMostRecentItem().lensType).isEqualTo(LensType.FULL_SCREEN)
            settings.update { it.copy(lensType = LensType.BUBBLE) }
            assertThat(awaitItem().lensType).isEqualTo(LensType.FULL_SCREEN)
            pro.state.value = ProState.PRO
            assertThat(awaitItem().lensType).isEqualTo(LensType.BUBBLE)
        }
    }

    @Test
    fun google_onlyWithPro_andTheGoogleAppInstalled() = runTest {
        val google = fakeApp(
            1,
        ).copy(key = AppKey(GoogleApp.PACKAGE, "com.google.android.googlequicksearchbox.SearchActivity", 0))
        repository.apps.value = listOf(AppEntry(fakeApp(0)))
        settings.update { it.copy(googleButton = true, swipeRightForGoogle = true) }
        val vm = viewModel()
        vm.uiState.test {
            with(expectMostRecentItem()) {
                assertThat(googleKey).isNull()
                assertThat(googleButton).isFalse()
            }
            pro.state.value = ProState.PRO
            with(awaitItem()) {
                // Pro, but no Google app.
                assertThat(googleButton).isFalse()
                assertThat(swipeRightForGoogle).isFalse()
                assertThat(indicator).isFalse()
            }
            repository.apps.value = listOf(AppEntry(fakeApp(0)), AppEntry(google))
            with(expectMostRecentItem()) {
                assertThat(googleKey).isEqualTo(google.key)
                assertThat(googleButton).isTrue()
                assertThat(swipeRightForGoogle).isTrue()
                assertThat(indicator).isTrue()
            }
            pro.state.value = ProState.FREE
            with(expectMostRecentItem()) {
                assertThat(googleButton).isFalse()
                assertThat(swipeRightForGoogle).isFalse()
            }
        }
    }

    @Test
    fun google_ignoresAWorkProfilesCopy() = runTest {
        val work = fakeApp(
            1,
        ).copy(
            key = AppKey(GoogleApp.PACKAGE, "com.google.android.googlequicksearchbox.SearchActivity", 10),
            isWorkProfile = true,
        )
        repository.apps.value = listOf(AppEntry(work))
        val vm = viewModel()
        vm.uiState.test { assertThat(expectMostRecentItem().googleKey).isNull() }
    }

    @Test
    fun widgetsPage_onlyWithPro_andTheSettingOn() = runTest {
        val vm = viewModel()
        vm.uiState.test {
            assertThat(expectMostRecentItem().widgetsPage).isFalse()
            settings.update { it.copy(widgetsPage = true) }
            assertThat(awaitItem().widgetsPage).isFalse()
            pro.state.value = ProState.PRO
            val on = awaitItem()
            assertThat(on.widgetsPage).isTrue()
            assertThat(on.widgets.map { it.id }).containsExactly(1)
        }
    }

    @Test
    fun folders_forMoveToFolder_onlyInFoldersMode_withPro() = runTest {
        repository.createFolder("Travel")
        val vm = viewModel()
        vm.uiState.test {
            assertThat(expectMostRecentItem().folders).isNull()
            settings.update { it.copy(grouping = GroupingType.FOLDERS) }
            assertThat(expectMostRecentItem().folders).isNull()
            pro.state.value = ProState.PRO
            assertThat(awaitItem().folders?.map { it.name }).containsExactly("Travel")
        }
    }
}

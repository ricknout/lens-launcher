package nickrout.lenslauncher.settings

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import nickrout.lenslauncher.FakeAppLauncher
import nickrout.lenslauncher.FakeAppRepository
import nickrout.lenslauncher.FakeAppShortcuts
import nickrout.lenslauncher.FakeCustomIcons
import nickrout.lenslauncher.FakeHomeRole
import nickrout.lenslauncher.FakeIconPackRepository
import nickrout.lenslauncher.FakeProRepository
import nickrout.lenslauncher.FakeSettingsRepository
import nickrout.lenslauncher.data.apps.AppEntry
import nickrout.lenslauncher.data.pro.ProState
import nickrout.lenslauncher.data.settings.GroupingType
import nickrout.lenslauncher.data.settings.IconShape
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.data.settings.SortType
import nickrout.lenslauncher.data.settings.ThemeMode
import nickrout.lenslauncher.fakeApp
import nickrout.lenslauncher.fakeIconPack
import nickrout.lenslauncher.home.GroupLabels
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class SettingsViewModelsTest {

    private val settings = FakeSettingsRepository()
    private val homeRole = FakeHomeRole(isDefault = false)

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private fun groupLabels() = GroupLabels(ApplicationProvider.getApplicationContext())

    private fun appsViewModel(repo: FakeAppRepository, pro: ProState = ProState.FREE) = AppsViewModel(
        repo,
        settings,
        FakeAppLauncher(),
        FakeProRepository(pro),
        FakeAppShortcuts(),
        FakeCustomIcons(),
        groupLabels(),
    )

    @Test
    fun apps_groupedByFirstLetter_inSectionsWithLooseAppsApart() = runTest {
        val repo = FakeAppRepository(
            listOf("Calendar", "Camera", "Maps", "Mail", "Notes").mapIndexed { i, label ->
                AppEntry(fakeApp(i, label))
            },
        )
        settings.settings.value = LauncherSettings(grouping = GroupingType.FIRST_LETTER)
        val vm = appsViewModel(repo)
        vm.uiState.test {
            val state = expectMostRecentItem()
            assertThat(state.grouping).isEqualTo(GroupingType.FIRST_LETTER)
            assertThat(state.sections.map { it.title to it.apps.map { e -> e.app.label } }).containsExactly(
                "C" to listOf("Calendar", "Camera"),
                "M" to listOf("Maps", "Mail"),
                null to listOf("Notes"),
            ).inOrder()
            // A search shows a flat list.
            vm.setQuery("ma")
            assertThat(awaitItem().sections).isEmpty()
        }
    }

    @Test
    fun apps_inFolders_listEachFolder_emptyOnesLast_andANewFolderTakesAnApp() = runTest {
        val repo = FakeAppRepository(
            listOf("Calendar", "Camera", "Maps").mapIndexed { i, label -> AppEntry(fakeApp(i, label)) },
        )
        settings.settings.value = LauncherSettings(grouping = GroupingType.FOLDERS)
        val vm = appsViewModel(repo, ProState.PRO)
        vm.createFolder("Empty")
        vm.createFolder("Travel", moving = repo.apps.value!![2].app.key)
        vm.uiState.test {
            val state = expectMostRecentItem()
            assertThat(state.folders.map { it.name }).containsExactly("Empty", "Travel").inOrder()
            assertThat(
                state.sections.map { Triple(it.title, it.folder?.name, it.apps.map { e -> e.app.label }) },
            ).containsExactly(
                Triple(null, null, listOf("Calendar", "Camera")),
                Triple("Travel", "Travel", listOf("Maps")),
                Triple("Empty", "Empty", emptyList<String>()),
            ).inOrder()
        }
    }

    @Test
    fun apps_reorder_movesAppsIntoFolders_andSavesTheOrder() = runTest {
        val repo = FakeAppRepository(
            listOf("Calendar", "Camera").mapIndexed { i, label -> AppEntry(fakeApp(i, label)) },
        )
        val vm = appsViewModel(repo, ProState.PRO)
        val (calendar, camera) = repo.apps.value!!.map { it.app.key }
        vm.reorder(listOf(camera, calendar), mapOf(calendar to 7L))
        assertThat(repo.apps.value!!.single { it.app.key == calendar }.folderId).isEqualTo(7L)
        assertThat(repo.apps.value!!.associate { it.app.key to it.position })
            .containsExactly(camera, 0, calendar, 1)
    }

    @Test
    fun apps_proGroupingWithoutPro_isntApplied() = runTest {
        val repo = FakeAppRepository(listOf(AppEntry(fakeApp(1, "Maps")), AppEntry(fakeApp(2, "Mail"))))
        settings.settings.value = LauncherSettings(grouping = GroupingType.CATEGORY)
        val vm = appsViewModel(repo)
        vm.uiState.test {
            val state = expectMostRecentItem()
            assertThat(state.grouping).isEqualTo(GroupingType.NONE)
            assertThat(state.sections).isEmpty()
        }
        vm.setGrouping(GroupingType.FIRST_LETTER)
        assertThat(settings.settings.value.grouping).isEqualTo(GroupingType.FIRST_LETTER)
    }

    private fun settingsViewModel() =
        SettingsViewModel(settings, homeRole, FakeIconPackRepository(), FakeAppRepository())

    @Test
    fun resetLens_keepsOtherSettings() = runTest {
        settings.settings.value = LauncherSettings(iconSizeDp = 40f, distortionFactor = 4f, hapticOnHover = true)
        settingsViewModel().resetLens()
        val s = settings.settings.value
        assertThat(s.iconSizeDp).isEqualTo(LauncherSettings.DEFAULT_ICON_SIZE_DP)
        assertThat(s.distortionFactor).isEqualTo(LauncherSettings.DEFAULT_DISTORTION_FACTOR)
        assertThat(s.hapticOnHover).isTrue()
    }

    @Test
    fun resetAppearance_and_resetFeedback_areScoped() = runTest {
        settings.settings.value = LauncherSettings(
            themeMode = ThemeMode.DARK,
            iconShape = IconShape.SUNNY,
            iconPack = "com.example.pack",
            hapticOnHover = true,
            scaleFactor = 3f,
        )
        val vm = settingsViewModel()
        vm.resetAppearance()
        assertThat(settings.settings.value.themeMode).isEqualTo(ThemeMode.SYSTEM)
        assertThat(settings.settings.value.iconShape).isEqualTo(IconShape.CIRCLE)
        assertThat(settings.settings.value.iconPack).isNull()
        assertThat(settings.settings.value.hapticOnHover).isTrue()
        vm.resetFeedback()
        assertThat(settings.settings.value.hapticOnHover).isFalse()
        assertThat(settings.settings.value.scaleFactor).isEqualTo(3f)
    }

    @Test
    fun iconPacks_areListedAndRelistedOnRefresh() = runTest {
        val packs = FakeIconPackRepository(listOf(fakeIconPack(1, "Arcticons")))
        val vm = SettingsViewModel(settings, homeRole, packs, FakeAppRepository())
        backgroundScope.launch { vm.iconPacks.collect {} }
        assertThat(vm.iconPacks.filterNotNull().first().map { it.label }).containsExactly("Arcticons")
        packs.packs = packs.packs + fakeIconPack(2, "Delta")
        vm.refreshIconPacks()
        assertThat(vm.iconPacks.filterNotNull().first { it.size == 2 }.map { it.label })
            .containsExactly("Arcticons", "Delta")
    }

    @Test
    fun refreshDefaultHome_picksUpChanges() = runTest {
        val vm = settingsViewModel()
        assertThat(vm.isDefaultHome.value).isFalse()
        homeRole.isDefault = true
        vm.refreshDefaultHome()
        assertThat(vm.isDefaultHome.value).isTrue()
    }

    @Test
    fun apps_searchFiltersAndCountsHidden() = runTest {
        val repo = FakeAppRepository(
            listOf(
                AppEntry(fakeApp(1, "Maps")),
                AppEntry(fakeApp(2, "Mail"), hidden = true),
                AppEntry(fakeApp(3, "Camera")),
            ),
        )
        val vm =
            AppsViewModel(
                repo,
                settings,
                FakeAppLauncher(),
                FakeProRepository(),
                FakeAppShortcuts(),
                FakeCustomIcons(),
                groupLabels(),
            )
        vm.uiState.test {
            assertThat(expectMostRecentItem().apps).hasSize(3)
            vm.setQuery("ma")
            val filtered = awaitItem()
            assertThat(filtered.apps.map { it.app.label }).containsExactly("Maps", "Mail")
            assertThat(filtered.hiddenCount).isEqualTo(1)
        }
    }

    @Test
    fun apps_visibilitySortAndActions() = runTest {
        val maps = fakeApp(1, "Maps")
        val repo = FakeAppRepository(listOf(AppEntry(maps)))
        val launcher = FakeAppLauncher()
        val vm =
            AppsViewModel(
                repo,
                settings,
                launcher,
                FakeProRepository(),
                FakeAppShortcuts(),
                FakeCustomIcons(),
                groupLabels(),
            )

        vm.setVisible(maps.key, false)
        assertThat(repo.apps.value!!.single().hidden).isTrue()
        vm.showAll()
        assertThat(repo.apps.value!!.single().hidden).isFalse()

        vm.setSortType(SortType.OPEN_COUNT_MOST_FIRST)
        assertThat(settings.settings.value.sortType).isEqualTo(SortType.OPEN_COUNT_MOST_FIRST)

        vm.openAppInfo(maps.key)
        vm.uninstall(maps.key)
        assertThat(launcher.infoOpened).containsExactly(maps.key)
        assertThat(launcher.uninstalled).containsExactly(maps.key)
    }

    @Test
    fun apps_customOrder_startsFromTheOrderOnScreen() = runTest {
        val apps = listOf(fakeApp(1, "Camera"), fakeApp(2, "Maps"), fakeApp(3, "Browser"))
        val repo = FakeAppRepository(apps.map { AppEntry(it) })
        val vm =
            AppsViewModel(
                repo,
                settings,
                FakeAppLauncher(),
                FakeProRepository(ProState.PRO),
                FakeAppShortcuts(),
                FakeCustomIcons(),
                groupLabels(),
            )

        vm.setSortType(SortType.CUSTOM)
        assertThat(repo.apps.value!!.map { it.position }).containsExactly(0, 1, 2).inOrder()
        assertThat(settings.settings.value.sortType).isEqualTo(SortType.CUSTOM)

        vm.setOrder(listOf(apps[2].key, apps[0].key, apps[1].key))
        assertThat(repo.apps.value!!.map { it.position }).containsExactly(1, 2, 0).inOrder()
    }

    @Test
    fun apps_customOrderWithoutPro_readsAsByName() = runTest {
        settings.update { it.copy(sortType = SortType.CUSTOM) }
        val pro = FakeProRepository(ProState.PRO)
        val vm =
            AppsViewModel(
                FakeAppRepository(emptyList()),
                settings,
                FakeAppLauncher(),
                pro,
                FakeAppShortcuts(),
                FakeCustomIcons(),
                groupLabels(),
            )
        vm.uiState.test {
            val owned = expectMostRecentItem()
            assertThat(owned.sortType).isEqualTo(SortType.CUSTOM)
            assertThat(owned.proLocked).isFalse()
            pro.state.value = ProState.FREE
            val free = awaitItem()
            assertThat(free.sortType).isEqualTo(SortType.LABEL_ASCENDING)
            assertThat(free.proLocked).isTrue()
        }
    }
}

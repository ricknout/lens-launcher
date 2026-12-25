package nickrout.lenslauncher.data.apps

import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import nickrout.lenslauncher.data.FakeAppSource
import nickrout.lenslauncher.data.FakeCustomIcons
import nickrout.lenslauncher.data.FakeIconTones
import nickrout.lenslauncher.data.FakeProRepository
import nickrout.lenslauncher.data.FakeSettingsRepository
import nickrout.lenslauncher.data.db.LensDatabase
import nickrout.lenslauncher.data.pro.ProState
import nickrout.lenslauncher.data.settings.GroupingType
import nickrout.lenslauncher.data.settings.IconShape
import nickrout.lenslauncher.data.settings.SortType
import nickrout.lenslauncher.data.testApp
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DefaultAppRepositoryTest {

    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), LensDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private val tones = FakeIconTones()
    private val source = FakeAppSource(listOf(testApp("Maps"), testApp("Browser"), testApp("Camera")))
    private val settings = FakeSettingsRepository()
    private val pro = FakeProRepository(ProState.PRO)
    private val icons = FakeCustomIcons()
    private val clock = Clock.fixed(Instant.ofEpochMilli(42_000), ZoneOffset.UTC)

    @After fun tearDown() = db.close()

    private fun kotlinx.coroutines.test.TestScope.repository() = DefaultAppRepository(
        source,
        db.appPrefsDao(),
        db.folderDao(),
        settings,
        pro,
        icons,
        tones,
        clock,
        backgroundScope,
    )

    private suspend fun AppRepository.labels() = apps.filterNotNull().first().map { it.app.label }

    @Test
    fun apps_areSortedPerSettings() = runTest {
        val repo = repository()
        assertThat(repo.labels()).containsExactly("Browser", "Camera", "Maps").inOrder()
        settings.update { it.copy(sortType = SortType.LABEL_DESCENDING) }
        assertThat(repo.apps.filterNotNull().first { it.first().app.label == "Maps" }.map { it.app.label })
            .containsExactly("Maps", "Camera", "Browser").inOrder()
    }

    @Test
    fun customOrder_followsTheStoredOrder_withNewAppsLast() = runTest {
        val repo = repository()
        repo.labels()
        val (maps, browser) = listOf("Maps", "Browser").map { label -> source.apps.first { it.label == label }.key }
        repo.setOrder(listOf(maps, browser))
        settings.update { it.copy(sortType = SortType.CUSTOM) }
        assertThat(repo.apps.filterNotNull().first { it.first().app.label == "Maps" }.map { it.app.label })
            .containsExactly("Maps", "Browser", "Camera").inOrder()
    }

    @Test
    fun customOrder_withoutPro_sortsByName_andComesBackWithPro() = runTest {
        val repo = repository()
        repo.labels()
        repo.setOrder(listOf("Maps", "Camera", "Browser").map { label -> source.apps.first { it.label == label }.key })
        settings.update { it.copy(sortType = SortType.CUSTOM) }
        repo.apps.filterNotNull().first { it.first().app.label == "Maps" }

        pro.state.value = ProState.FREE
        assertThat(repo.apps.filterNotNull().first { it.first().app.label == "Browser" }.map { it.app.label })
            .containsExactly("Browser", "Camera", "Maps").inOrder()

        pro.state.value = ProState.PRO
        assertThat(repo.apps.filterNotNull().first { it.first().app.label == "Maps" }.map { it.app.label })
            .containsExactly("Maps", "Camera", "Browser").inOrder()
    }

    @Test
    fun customize_renamesTheApp_andSortsByTheNewName() = runTest {
        val repo = repository()
        repo.labels()
        val maps = source.apps.first { it.label == "Maps" }.key
        assertThat(repo.customize(maps, "  Atlas  ", IconChange.Keep)).isTrue()
        val entries = repo.apps.filterNotNull().first { list -> list.any { it.app.label == "Atlas" } }
        assertThat(entries.map { it.app.label }).containsExactly("Atlas", "Browser", "Camera").inOrder()
        assertThat(entries.first().customLabel).isEqualTo("Atlas")
        assertThat(entries.first().originalLabel).isEqualTo("Maps")
    }

    @Test
    fun customize_cutsLongNames_andBlankMeansTheAppsOwn() = runTest {
        val repo = repository()
        repo.labels()
        val maps = source.apps.first { it.label == "Maps" }.key
        repo.customize(maps, "x".repeat(40), IconChange.Keep)
        assertThat(
            repo.apps.filterNotNull().first { list -> list.any { it.customLabel != null } }
                .single { it.app.key == maps }.app.label,
        ).hasLength(AppRepository.MAX_LABEL_LENGTH)
        repo.customize(maps, "   ", IconChange.Keep)
        assertThat(
            repo.apps.filterNotNull().first { list -> list.none { it.customLabel != null } }
                .single { it.app.key == maps }.app.label,
        ).isEqualTo("Maps")
    }

    @Test
    fun customize_setsAndResetsTheIcon() = runTest {
        val repo = repository()
        repo.labels()
        val camera = source.apps.first { it.label == "Camera" }
        assertThat(repo.customize(camera.key, null, IconChange.Set(Uri.parse("content://photo")))).isTrue()
        val custom = repo.apps.filterNotNull().first { list -> list.any { it.customIcon } }.single { it.customIcon }
        assertThat(custom.app.icon.getPixel(0, 0)).isEqualTo(android.graphics.Color.RED)
        assertThat(custom.app.icon.width).isEqualTo(camera.icon.width)

        repo.customize(camera.key, null, IconChange.Reset)
        val own = repo.apps.filterNotNull().first { list -> list.none { it.customIcon } }.single {
            it.app.key ==
                camera.key
        }
        assertThat(own.app.icon).isSameInstanceAs(camera.icon)
        assertThat(icons.saved).isEmpty()
    }

    @Test
    fun customize_withAnUnreadableImage_keepsTheIcon() = runTest {
        val repo = repository()
        repo.labels()
        val camera = source.apps.first { it.label == "Camera" }.key
        assertThat(repo.customize(camera, "Snaps", IconChange.Set(Uri.parse("unreadable")))).isFalse()
        val entry = repo.apps.filterNotNull().first { list -> list.any { it.customLabel != null } }
            .single { it.app.key == camera }
        assertThat(entry.customIcon).isFalse()
        assertThat(entry.app.label).isEqualTo("Snaps")
    }

    @Test
    fun customizations_showOnlyWithPro_butAreKept() = runTest {
        val repo = repository()
        repo.labels()
        val maps = source.apps.first { it.label == "Maps" }.key
        repo.customize(maps, "Atlas", IconChange.Set(Uri.parse("content://photo")))
        repo.apps.filterNotNull().first { list -> list.any { it.app.label == "Atlas" } }

        pro.state.value = ProState.FREE
        val free = repo.apps.filterNotNull().first { list -> list.none { it.app.label == "Atlas" } }
            .single { it.app.key == maps }
        assertThat(free.app.label).isEqualTo("Maps")
        assertThat(free.customLabel).isEqualTo("Atlas")
        assertThat(free.customIcon).isTrue()

        pro.state.value = ProState.PRO
        assertThat(repo.apps.filterNotNull().first { list -> list.any { it.app.label == "Atlas" } }).isNotEmpty()
    }

    @Test
    fun locks_applyOnlyWithPro_butAreKept() = runTest {
        val repo = repository()
        repo.labels()
        val maps = source.apps.first { it.label == "Maps" }.key
        repo.setLocked(maps, true)
        val locked = repo.apps.filterNotNull().first { list -> list.any { it.locked } }.filter { it.locked }
        assertThat(locked.map { it.app.key }).containsExactly(maps)

        pro.state.value = ProState.FREE
        assertThat(repo.apps.filterNotNull().first { list -> list.none { it.locked } }).hasSize(3)

        pro.state.value = ProState.PRO
        assertThat(repo.apps.filterNotNull().first { list -> list.any { it.locked } }.single { it.locked }.app.key)
            .isEqualTo(maps)

        repo.setLocked(maps, false)
        assertThat(repo.apps.filterNotNull().first { list -> list.none { it.locked } }).hasSize(3)
    }

    @Test
    fun setHidden_marksEntryHidden() = runTest {
        val repo = repository()
        repo.labels()
        val maps = source.apps.first { it.label == "Maps" }.key
        repo.setHidden(maps, true)
        val entry = repo.apps.filterNotNull().first { list -> list.any { it.hidden } }.single { it.hidden }
        assertThat(entry.app.key).isEqualTo(maps)

        repo.unhideAll()
        assertThat(repo.apps.filterNotNull().first { list -> list.none { it.hidden } }).hasSize(3)
    }

    @Test
    fun recordLaunch_incrementsOpenCountWithTimestamp() = runTest {
        val repo = repository()
        repo.labels()
        val camera = source.apps.first { it.label == "Camera" }.key
        repo.recordLaunch(camera)
        repo.recordLaunch(camera)
        val entry = repo.apps.filterNotNull().first { list -> list.any { it.openCount == 2L } }
            .single { it.app.key == camera }
        assertThat(entry.lastOpenedAt).isEqualTo(42_000)
    }

    @Test
    fun sourceChange_reloadsApps() = runTest {
        val repo = repository()
        repo.labels()
        source.apps = source.apps + testApp("Drive")
        source.notifyChanged()
        assertThat(repo.apps.filterNotNull().first { it.size == 4 }.map { it.app.label }).contains("Drive")
    }

    @Test
    fun iconShapeChange_reloadsWithShape() = runTest {
        val repo = repository()
        repo.labels()
        backgroundScope.launch { repo.apps.collect {} }
        assertThat(source.lastIconShape.value).isEqualTo(IconShape.CIRCLE)
        settings.update { it.copy(iconShape = IconShape.FOUR_SIDED_COOKIE) }
        assertThat(source.lastIconShape.first { it == IconShape.FOUR_SIDED_COOKIE }).isNotNull()
    }

    @Test
    fun iconPackChange_reloadsWithPack() = runTest {
        val repo = repository()
        repo.labels()
        backgroundScope.launch { repo.apps.collect {} }
        assertThat(source.lastIconPack.value).isNull()
        settings.update { it.copy(iconPack = "com.example.pack") }
        assertThat(source.lastIconPack.first { it == "com.example.pack" }).isNotNull()
    }

    @Test
    fun monochrome_loadsWithTheThemesTones_andReloadsWhenTheyChange() = runTest {
        val repo = repository()
        repo.labels()
        backgroundScope.launch { repo.apps.collect {} }
        assertThat(source.lastMonochrome.value).isNull()

        settings.update { it.copy(monochromeIcons = true) }
        assertThat(source.lastMonochrome.first { it != null }).isEqualTo(IconTones.FALLBACK_LIGHT)

        tones.tones.value = IconTones.FALLBACK_DARK
        assertThat(source.lastMonochrome.first { it == IconTones.FALLBACK_DARK }).isNotNull()

        settings.update { it.copy(monochromeIcons = false) }
        assertThat(source.lastMonochrome.first { it == null }).isNull()
    }

    @Test
    fun themeChange_withoutMonochrome_doesNotReload() = runTest {
        val repo = repository()
        repo.labels()
        backgroundScope.launch { repo.apps.collect {} }
        testScheduler.advanceUntilIdle()
        val loads = source.loads
        tones.tones.value = IconTones.FALLBACK_DARK
        testScheduler.advanceUntilIdle()
        assertThat(source.loads).isEqualTo(loads)
    }

    @Test
    fun dateChange_reloadsOnlyWithAnIconPack() = runTest {
        val repo = repository()
        repo.labels()
        backgroundScope.launch { repo.apps.collect {} }
        testScheduler.advanceUntilIdle()
        // Without a pack nothing shows the date, so it isn't listened for.
        assertThat(source.dateSubscribers.value).isEqualTo(0)

        settings.update { it.copy(iconPack = "com.example.pack") }
        source.lastIconPack.first { it == "com.example.pack" }
        source.dateSubscribers.first { it > 0 }
        val loads = source.loads
        source.notifyDateChanged()
        assertThat(source.loadCount.first { it > loads }).isEqualTo(loads + 1)
    }

    private suspend fun AppRepository.home(predicate: (List<String>) -> Boolean = { true }) =
        homeNodes.filterNotNull().map { nodes ->
            nodes.map { node ->
                when (node) {
                    is HomeNode.App -> node.entry.app.label

                    is HomeNode.Group -> "${(node.key as? GroupKey.InFolder)?.folder?.name ?: node.key}" +
                        node.apps.map { it.app.label }
                }
            }
        }.first(predicate)

    @Test
    fun homeNodes_groupPerTheSetting_andLeaveHiddenAppsOut() = runTest {
        source.apps = listOf(testApp("Maps"), testApp("Mail"), testApp("Browser"), testApp("Music"))
        val repo = repository()
        repo.labels()
        repo.setHidden(source.apps.first { it.label == "Music" }.key, true)
        settings.update { it.copy(grouping = GroupingType.FIRST_LETTER) }
        assertThat(
            repo.home { nodes ->
                nodes.none { "Music" in it }
            },
        ).containsExactly("Browser", "Letter(letter=M)[Mail, Maps]").inOrder()
    }

    @Test
    fun homeNodes_groupSingleApps_whenSetTo() = runTest {
        source.apps = listOf(testApp("Maps"), testApp("Mail"), testApp("Browser"))
        val repo = repository()
        repo.labels()
        settings.update { it.copy(grouping = GroupingType.FIRST_LETTER, groupSingleApps = true) }
        assertThat(repo.home { nodes -> nodes.none { it == "Browser" } })
            .containsExactly("Letter(letter=B)[Browser]", "Letter(letter=M)[Mail, Maps]").inOrder()
    }

    @Test
    fun folders_holdTheirApps_andDeletingOneLeavesThemLoose() = runTest {
        val repo = repository()
        repo.labels()
        val travel = repo.createFolder("  Travel  ")
        assertThat(repo.folders.first { it.isNotEmpty() }.single().name).isEqualTo("Travel")
        repo.moveToFolder(source.apps.first { it.label == "Maps" }.key, travel)
        settings.update { it.copy(grouping = GroupingType.FOLDERS) }
        assertThat(repo.home { "Travel[Maps]" in it }).containsExactly("Browser", "Camera", "Travel[Maps]").inOrder()

        repo.deleteFolder(travel)
        assertThat(repo.home { "Maps" in it }).containsExactly("Browser", "Camera", "Maps").inOrder()
    }

    @Test
    fun proGroupings_withoutPro_groupNothing_andComeBackWithPro() = runTest {
        val repo = repository()
        repo.labels()
        repo.moveToFolder(source.apps.first { it.label == "Maps" }.key, repo.createFolder("Travel"))
        settings.update { it.copy(grouping = GroupingType.FOLDERS) }
        repo.home { "Travel[Maps]" in it }

        pro.state.value = ProState.FREE
        assertThat(repo.home { "Maps" in it }).containsExactly("Browser", "Camera", "Maps").inOrder()
        pro.state.value = ProState.PRO
        assertThat(repo.home { "Travel[Maps]" in it }).contains("Travel[Maps]")
    }
}

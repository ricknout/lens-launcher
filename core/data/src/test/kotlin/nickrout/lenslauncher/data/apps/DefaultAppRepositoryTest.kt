package nickrout.lenslauncher.data.apps

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import nickrout.lenslauncher.data.FakeAppSource
import nickrout.lenslauncher.data.FakeProRepository
import nickrout.lenslauncher.data.FakeSettingsRepository
import nickrout.lenslauncher.data.db.LensDatabase
import nickrout.lenslauncher.data.pro.ProState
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
    private val source = FakeAppSource(listOf(testApp("Maps"), testApp("Browser"), testApp("Camera")))
    private val settings = FakeSettingsRepository()
    private val pro = FakeProRepository(ProState.PRO)
    private val clock = Clock.fixed(Instant.ofEpochMilli(42_000), ZoneOffset.UTC)

    @After fun tearDown() = db.close()

    private fun kotlinx.coroutines.test.TestScope.repository() =
        DefaultAppRepository(source, db.appPrefsDao(), settings, pro, clock, backgroundScope)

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
}

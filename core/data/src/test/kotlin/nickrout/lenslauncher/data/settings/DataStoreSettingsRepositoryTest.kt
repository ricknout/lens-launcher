package nickrout.lenslauncher.data.settings

import android.graphics.Color
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import nickrout.lenslauncher.lens.LensType
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class DataStoreSettingsRepositoryTest {

    @get:Rule val tmp = TemporaryFolder()

    private val testScope = TestScope(UnconfinedTestDispatcher())
    private val dataStore = PreferenceDataStoreFactory.create(scope = testScope.backgroundScope) {
        tmp.newFile("settings.preferences_pb").also { it.delete() }
    }
    private val repository = DataStoreSettingsRepository(dataStore)

    @Test
    fun emptyStore_emitsDefaults() = testScope.runTest {
        assertThat(repository.settings.first()).isEqualTo(LauncherSettings())
    }

    @Test
    fun update_persistsValues() = testScope.runTest {
        repository.update {
            it.copy(
                distortionFactor = 4f,
                lensType = LensType.BUBBLE,
                bubbleRadiusDp = 200f,
                bubbleMagnification = 3f,
                hapticOnHover = true,
                background = BackgroundMode.COLOR,
                backgroundColor = Color.RED,
                iconShape = IconShape.SEVEN_SIDED_COOKIE,
                iconPack = "com.example.pack",
                monochromeIcons = true,
                sortType = SortType.OPEN_COUNT_MOST_FIRST,
                themeMode = ThemeMode.DARK,
            )
        }
        val s = repository.settings.first()
        assertThat(s.distortionFactor).isEqualTo(4f)
        assertThat(s.lensType).isEqualTo(LensType.BUBBLE)
        assertThat(s.bubbleRadiusDp).isEqualTo(200f)
        assertThat(s.bubbleMagnification).isEqualTo(3f)
        assertThat(s.hapticOnHover).isTrue()
        assertThat(s.background).isEqualTo(BackgroundMode.COLOR)
        assertThat(s.backgroundColor).isEqualTo(Color.RED)
        assertThat(s.iconShape).isEqualTo(IconShape.SEVEN_SIDED_COOKIE)
        assertThat(s.iconPack).isEqualTo("com.example.pack")
        assertThat(s.monochromeIcons).isTrue()
        assertThat(s.sortType).isEqualTo(SortType.OPEN_COUNT_MOST_FIRST)
        assertThat(s.themeMode).isEqualTo(ThemeMode.DARK)
    }

    @Test
    fun update_clampsOutOfRangeValues() = testScope.runTest {
        repository.update {
            it.copy(
                iconSizeDp = 500f,
                distortionFactor = 0f,
                scaleFactor = 99f,
                animationDurationMs = 1,
                bubbleRadiusDp = 9999f,
                bubbleMagnification = 9f,
            )
        }
        val s = repository.settings.first()
        assertThat(s.iconSizeDp).isEqualTo(LauncherSettings.ICON_SIZE_RANGE.endInclusive)
        assertThat(s.distortionFactor).isEqualTo(LauncherSettings.DISTORTION_RANGE.start)
        assertThat(s.scaleFactor).isEqualTo(LauncherSettings.SCALE_RANGE.endInclusive)
        assertThat(s.animationDurationMs).isEqualTo(LauncherSettings.ANIMATION_DURATION_RANGE.first)
        assertThat(s.bubbleRadiusDp).isEqualTo(LauncherSettings.BUBBLE_RADIUS_RANGE.endInclusive)
        assertThat(s.bubbleMagnification).isEqualTo(LauncherSettings.BUBBLE_MAGNIFICATION_RANGE.endInclusive)
    }

    @Test
    fun nullableValues_canBeCleared() = testScope.runTest {
        repository.update { it.copy(highlightColor = Color.BLUE, backgroundColor = Color.RED, iconPack = "a.pack") }
        repository.update { it.copy(highlightColor = null, backgroundColor = null, iconPack = null) }
        val s = repository.settings.first()
        assertThat(s.highlightColor).isNull()
        assertThat(s.backgroundColor).isNull()
        assertThat(s.iconPack).isNull()
    }

    @Test
    fun unknownEnumValue_fallsBackToDefault() = testScope.runTest {
        dataStore.edit { it[stringPreferencesKey("sort_type")] = "REMOVED_SORT" }
        assertThat(repository.settings.first().sortType).isEqualTo(SortType.LABEL_ASCENDING)
    }

    @Test
    fun withDefaultLens_onlyResetsLensValues() {
        val custom = LauncherSettings(iconSizeDp = 40f, scaleFactor = 3f, hapticOnHover = true)
        val reset = custom.withDefaultLens()
        assertThat(reset.iconSizeDp).isEqualTo(LauncherSettings.DEFAULT_ICON_SIZE_DP)
        assertThat(reset.scaleFactor).isEqualTo(LauncherSettings.DEFAULT_SCALE_FACTOR)
        assertThat(reset.hapticOnHover).isTrue()
    }

    @Test
    fun searchAndGestures_persist_andHomesResetTurnsThemOff() = testScope.runTest {
        repository.update {
            it.copy(
                searchButton = true,
                settingsButton = true,
                googleButton = true,
                swipeUpToSearch = true,
                swipeDownForNotifications = true,
                swipeRightForGoogle = true,
                wallpaperScrim = false,
            )
        }
        val s = repository.settings.first()
        assertThat(s.searchButton).isTrue()
        assertThat(s.settingsButton).isTrue()
        assertThat(s.swipeUpToSearch).isTrue()
        assertThat(s.swipeDownForNotifications).isTrue()
        assertThat(s.googleButton).isTrue()
        assertThat(s.swipeRightForGoogle).isTrue()
        assertThat(s.wallpaperScrim).isFalse()
        with(s.withDefaultHome()) {
            assertThat(wallpaperScrim).isTrue()
            assertThat(searchButton).isFalse()
            assertThat(settingsButton).isFalse()
            assertThat(swipeUpToSearch).isFalse()
            assertThat(swipeDownForNotifications).isFalse()
            assertThat(googleButton).isFalse()
            assertThat(swipeRightForGoogle).isFalse()
        }
    }

    @Test
    fun eachPagesReset_onlyResetsItsOwnValues() {
        val custom = LauncherSettings(
            iconSizeDp = 40f,
            themeMode = ThemeMode.DARK,
            monochromeIcons = true,
            widgetsPage = true,
            hapticOnHover = !LauncherSettings().hapticOnHover,
        )
        with(custom.withDefaultAppearance()) {
            assertThat(themeMode).isEqualTo(LauncherSettings().themeMode)
            assertThat(monochromeIcons).isFalse()
            assertThat(iconSizeDp).isEqualTo(40f)
            assertThat(widgetsPage).isTrue()
        }
        with(custom.withDefaultHome()) {
            assertThat(widgetsPage).isEqualTo(LauncherSettings().widgetsPage)
            assertThat(themeMode).isEqualTo(ThemeMode.DARK)
        }
        with(custom.withDefaultFeedback()) {
            assertThat(hapticOnHover).isEqualTo(LauncherSettings().hapticOnHover)
            assertThat(widgetsPage).isTrue()
        }
    }

    @Test
    fun atDefaults_eachPagesResetChangesNothing() {
        val defaults = LauncherSettings()
        assertThat(defaults.withDefaultLens()).isEqualTo(defaults)
        assertThat(defaults.withDefaultAppearance()).isEqualTo(defaults)
        assertThat(defaults.withDefaultHome()).isEqualTo(defaults)
        assertThat(defaults.withDefaultFeedback()).isEqualTo(defaults)
    }
}

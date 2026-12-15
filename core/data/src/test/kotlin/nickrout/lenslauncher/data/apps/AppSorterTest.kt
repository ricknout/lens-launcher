package nickrout.lenslauncher.data.apps

import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.data.settings.SortType
import nickrout.lenslauncher.data.testApp
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppSorterTest {

    private val calc = AppEntry(testApp("calculator", installTime = 300, color = Color.BLUE), openCount = 5)
    private val browser = AppEntry(testApp("Browser", installTime = 100, color = Color.RED), openCount = 1)
    private val maps = AppEntry(testApp("Maps", installTime = 200, color = Color.GREEN), openCount = 9)
    private val all = listOf(maps, calc, browser)

    private fun sorted(type: SortType) = AppSorter.sort(all, type).map { it.app.label }

    @Test fun labelAscending_isCaseInsensitive() =
        assertThat(sorted(SortType.LABEL_ASCENDING)).containsExactly("Browser", "calculator", "Maps").inOrder()

    @Test fun custom_followsPositions_thenUnplacedByName() {
        val placed = listOf(maps.copy(position = 0), browser.copy(position = 1), calc)
        assertThat(AppSorter.sort(placed.shuffled(), SortType.CUSTOM).map { it.app.label })
            .containsExactly("Maps", "Browser", "calculator").inOrder()
    }

    @Test fun custom_withNothingPlaced_isByName() =
        assertThat(sorted(SortType.CUSTOM)).containsExactly("Browser", "calculator", "Maps").inOrder()

    @Test fun labelDescending() =
        assertThat(sorted(SortType.LABEL_DESCENDING)).containsExactly("Maps", "calculator", "Browser").inOrder()

    @Test fun installNewestFirst() = assertThat(
        sorted(SortType.INSTALL_DATE_NEWEST_FIRST),
    ).containsExactly("calculator", "Maps", "Browser").inOrder()

    @Test fun installOldestFirst() = assertThat(
        sorted(SortType.INSTALL_DATE_OLDEST_FIRST),
    ).containsExactly("Browser", "Maps", "calculator").inOrder()

    @Test fun hueAscending_redGreenBlue() =
        assertThat(sorted(SortType.ICON_HUE_ASCENDING)).containsExactly("Browser", "Maps", "calculator").inOrder()

    @Test fun hueDescending() =
        assertThat(sorted(SortType.ICON_HUE_DESCENDING)).containsExactly("calculator", "Maps", "Browser").inOrder()

    @Test fun hueAscending_neutralIconsLastFromLightToDark() {
        val pink = AppEntry(testApp("Pink", color = 0xFFE91E63.toInt()))
        val deepRed = AppEntry(testApp("Deep red", color = 0xFFD50032.toInt()))
        val white = AppEntry(testApp("White", color = 0xFFF5F5F5.toInt()))
        val black = AppEntry(testApp("Black", color = 0xFF111111.toInt()))
        val gray = AppEntry(testApp("Gray", color = 0xFF888888.toInt()))
        val sorted = AppSorter.sort(
            listOf(black, maps, gray, pink, calc, white, browser, deepRed),
            SortType.ICON_HUE_ASCENDING,
        )
        // Deep red (~346°) starts the wheel next to red; pink (~340°) ends it. Neutrals follow, light to dark.
        assertThat(sorted.map { it.app.label })
            .containsExactly("Deep red", "Browser", "Maps", "calculator", "Pink", "White", "Gray", "Black")
            .inOrder()
    }

    @Test fun hueDescending_reversesTheWheelButKeepsNeutralsLast() {
        val gray = AppEntry(testApp("Gray", color = 0xFF888888.toInt()))
        assertThat(AppSorter.sort(all + gray, SortType.ICON_HUE_DESCENDING).map { it.app.label })
            .containsExactly("calculator", "Maps", "Browser", "Gray")
            .inOrder()
    }

    @Test fun openCountMostFirst() =
        assertThat(sorted(SortType.OPEN_COUNT_MOST_FIRST)).containsExactly("Maps", "calculator", "Browser").inOrder()

    @Test fun openCountLeastFirst() =
        assertThat(sorted(SortType.OPEN_COUNT_LEAST_FIRST)).containsExactly("Browser", "calculator", "Maps").inOrder()

    @Test fun ties_fallBackToLabel() {
        val a = AppEntry(testApp("Zed", installTime = 1))
        val b = AppEntry(testApp("Alpha", installTime = 1))
        assertThat(AppSorter.sort(listOf(a, b), SortType.INSTALL_DATE_NEWEST_FIRST).map { it.app.label })
            .containsExactly("Alpha", "Zed").inOrder()
    }

    @Test fun isNew_onlyWithinWindowAndNeverOpened() {
        val now = 10 * LauncherSettings.NEW_APP_DURATION_MS
        val fresh = testApp("Fresh", installTime = now - 1000)
        assertThat(AppEntry(fresh).isNew(now)).isTrue()
        assertThat(AppEntry(fresh, openCount = 1).isNew(now)).isFalse()
        assertThat(AppEntry(testApp("Old", installTime = now - LauncherSettings.NEW_APP_DURATION_MS - 1)).isNew(now))
            .isFalse()
    }
}

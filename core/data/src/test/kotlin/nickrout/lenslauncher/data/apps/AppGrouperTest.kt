package nickrout.lenslauncher.data.apps

import android.content.pm.ApplicationInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.util.Locale
import nickrout.lenslauncher.data.settings.GroupingType
import nickrout.lenslauncher.data.settings.SortType
import nickrout.lenslauncher.data.testApp
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppGrouperTest {

    private fun app(
        label: String,
        installTime: Long = 0,
        category: Int = LauncherApp.NO_CATEGORY,
        work: Boolean = false,
    ) = AppEntry(testApp(label, installTime).copy(category = category, isWorkProfile = work))

    /** Each node as text: an app's name, or a group as "key[apps]". */
    private fun List<HomeNode>.describe(): List<String> = map { node ->
        when (node) {
            is HomeNode.App -> node.entry.app.label
            is HomeNode.Group -> "${node.key.describe()}${node.apps.map { it.app.label }}"
        }
    }

    private fun GroupKey.describe(): String = when (this) {
        is GroupKey.Letter -> letter
        is GroupKey.Category -> "category $category"
        GroupKey.Work -> "Work"
        is GroupKey.InFolder -> folder.name
    }

    private fun sortedByName(vararg entries: AppEntry) = AppSorter.sort(entries.toList(), SortType.LABEL_ASCENDING)

    @Test
    fun none_keepsEveryAppLoose_inOrder() {
        val apps = sortedByName(app("Maps"), app("Mail"), app("Browser"))
        assertThat(AppGrouper.group(apps, GroupingType.NONE, emptyList()).describe())
            .containsExactly("Browser", "Mail", "Maps").inOrder()
    }

    @Test
    fun firstLetter_groupsByLetter_andLeavesASingleAppLoose() {
        val apps = sortedByName(app("Maps"), app("Mail"), app("Browser"), app("Calendar"), app("Camera"))
        assertThat(AppGrouper.group(apps, GroupingType.FIRST_LETTER, emptyList()).describe())
            .containsExactly("Browser", "C[Calendar, Camera]", "M[Mail, Maps]").inOrder()
    }

    @Test
    fun firstLetter_withSingleApps_groupsASingleAppToo() {
        val apps = sortedByName(app("Maps"), app("Mail"), app("Browser"))
        assertThat(AppGrouper.group(apps, GroupingType.FIRST_LETTER, emptyList(), singleApps = true).describe())
            .containsExactly("B[Browser]", "M[Mail, Maps]").inOrder()
    }

    @Test
    fun firstLetter_foldsAccents_andCase() {
        val apps = sortedByName(app("Éclair"), app("email"), app("Ölfarbe"), app("Opera"))
        assertThat(AppGrouper.group(apps, GroupingType.FIRST_LETTER, emptyList()).describe())
            .containsExactly("E[Éclair, email]", "O[Ölfarbe, Opera]").inOrder()
    }

    @Test
    fun firstLetter_putsDigitsAndSymbolsUnderHash() {
        val apps = sortedByName(app("1Password"), app("+Plus"), app("Zoom"))
        assertThat(AppGrouper.group(apps, GroupingType.FIRST_LETTER, emptyList()).describe())
            .containsExactly("#[+Plus, 1Password]", "Zoom").inOrder()
    }

    @Test
    fun letterOf_namesWithNoLetter() {
        assertThat(AppGrouper.letterOf("  ")).isEqualTo(AppGrouper.OTHER)
        assertThat(AppGrouper.letterOf("  maps")).isEqualTo("M")
        assertThat(AppGrouper.letterOf("ımage", Locale.ROOT)).isEqualTo("I")
    }

    @Test
    fun aGroupSitsWhereItsFirstAppWould_underAnySort() {
        // Newest first: Maps (3), Browser (2), Mail (1), Bank (0). Both M and B groups start where their newest app is.
        val apps = AppSorter.sort(
            listOf(app("Mail", 1), app("Bank", 0), app("Maps", 3), app("Browser", 2)),
            SortType.INSTALL_DATE_NEWEST_FIRST,
        )
        assertThat(AppGrouper.group(apps, GroupingType.FIRST_LETTER, emptyList()).describe())
            .containsExactly("M[Maps, Mail]", "B[Browser, Bank]").inOrder()
    }

    @Test
    fun category_groupsDeclaredCategories_andLeavesTheRestLoose() {
        val games = ApplicationInfo.CATEGORY_GAME
        val apps = sortedByName(
            app("Chess", category = games),
            app("Go", category = games),
            app("Maps", category = ApplicationInfo.CATEGORY_MAPS),
            app("Notes"),
        )
        assertThat(AppGrouper.group(apps, GroupingType.CATEGORY, emptyList()).describe())
            .containsExactly("category $games[Chess, Go]", "Maps", "Notes").inOrder()
    }

    @Test
    fun workProfile_groupsWorkApps_andLeavesPersonalAppsLoose() {
        val apps = sortedByName(app("Mail"), app("Mail", work = true), app("Slack", work = true), app("Zoom"))
        assertThat(AppGrouper.group(apps, GroupingType.WORK_PROFILE, emptyList()).describe())
            .containsExactly("Mail", "Work[Mail, Slack]", "Zoom").inOrder()
    }

    @Test
    fun folders_holdTheirApps_evenOne_andUnknownFoldersAreLoose() {
        val travel = Folder(1, "Travel", 0)
        val solo = Folder(2, "Solo", 1)
        val apps = sortedByName(
            app("Maps").copy(folderId = 1),
            app("Airline").copy(folderId = 1),
            app("Notes").copy(folderId = 2),
            app("Browser"),
            app("Old").copy(folderId = 99),
        )
        assertThat(AppGrouper.group(apps, GroupingType.FOLDERS, listOf(travel, solo)).describe())
            .containsExactly("Travel[Airline, Maps]", "Browser", "Solo[Notes]", "Old").inOrder()
    }
}

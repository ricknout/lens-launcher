package nickrout.lenslauncher.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import nickrout.lenslauncher.apps.FolderNameContent
import nickrout.lenslauncher.apps.MoveToFolderContent
import nickrout.lenslauncher.data.apps.AppEntry
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.apps.Folder
import nickrout.lenslauncher.data.settings.GroupingType
import nickrout.lenslauncher.data.settings.SortType
import nickrout.lenslauncher.data.settings.ThemeMode
import nickrout.lenslauncher.fakeApp
import nickrout.lenslauncher.theme.LensTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class FoldersTest {

    @get:Rule val compose = createComposeRule()

    private val travel = Folder(1, "Travel", 0)
    private val empty = Folder(2, "Empty", 1)

    private fun themed(content: @Composable () -> Unit) {
        compose.setContent { LensTheme(ThemeMode.LIGHT, dynamicColor = false, content = content) }
    }

    /** Calendar loose, Camera and Maps in Travel, Notes loose, and an empty folder last. */
    private fun folderApps(
        onReorder: (List<AppKey>, Map<AppKey, Long?>) -> Unit = { _, _ -> },
        onMoveToFolder: (AppKey, Long?) -> Unit = { _, _ -> },
        onRenameFolder: (Long, String) -> Unit = { _, _ -> },
        onDeleteFolder: (Long) -> Unit = {},
    ) {
        val labels = listOf("Calendar", "Camera", "Maps", "Notes")
        val entries = labels.mapIndexed { i, label ->
            AppEntry(fakeApp(i, label), folderId = travel.id.takeIf { label == "Camera" || label == "Maps" })
        }
        themed {
            AppsScreen(
                state = AppsUiState(
                    loading = false,
                    apps = entries,
                    sortType = SortType.CUSTOM,
                    grouping = GroupingType.FOLDERS,
                    sections = listOf(
                        AppSection(null, entries.subList(0, 1)),
                        AppSection("Travel", entries.subList(1, 3), travel),
                        AppSection(null, entries.subList(3, 4)),
                        AppSection("Empty", emptyList(), empty),
                    ),
                    folders = listOf(travel, empty),
                    proOffered = true,
                    proLocked = false,
                ),
                onQueryChange = {},
                onVisibleChange = { _, _ -> },
                onShowAll = {},
                onSortTypeChange = {},
                onAppInfo = {},
                onUninstall = {},
                onBack = {},
                onReorder = onReorder,
                onMoveToFolder = onMoveToFolder,
                onRenameFolder = onRenameFolder,
                onDeleteFolder = onDeleteFolder,
            )
        }
    }

    private fun moveAction(label: String, action: String) {
        val node = compose.onNodeWithContentDescription("Reorder $label").fetchSemanticsNode()
        compose.runOnUiThread { node.config[SemanticsActions.CustomActions].single { it.label == action }.action() }
        compose.waitForIdle()
    }

    @Test
    fun folders_showUnderHeadings_withEmptyOnesLast() {
        folderApps()
        compose.onNode(hasContentDescription("Travel, 2 apps") and isHeading()).assertExists()
        compose.onNode(hasContentDescription("Empty, 0 apps") and isHeading()).assertExists()
        compose.onNodeWithText("Move apps here from their menus.").assertExists()
        compose.onNodeWithText("New folder").assertExists()
    }

    @Test
    fun movingUpAcrossAHeading_movesAnAppIntoTheFolder_whereItIs() {
        var saved: Pair<List<String>, Map<String, Long?>>? = null
        folderApps(onReorder = { keys, moves ->
            saved = keys.map { it.packageName } to moves.mapKeys { it.key.packageName }
        })
        moveAction("Notes", "Move up")
        val (order, moves) = saved!!
        assertThat(order).containsExactly(
            "com.example.app0",
            "com.example.app1",
            "com.example.app2",
            "com.example.app3",
        ).inOrder()
        assertThat(moves).containsExactly("com.example.app3", travel.id)
    }

    @Test
    fun movingUpOutOfAFolder_leavesTheAppLoose() {
        var moves: Map<String, Long?>? = null
        folderApps(onReorder = { _, m -> moves = m.mapKeys { it.key.packageName } })
        moveAction("Camera", "Move up")
        assertThat(moves).containsExactly("com.example.app1", null)
    }

    @Test
    fun theAppMenu_movesAnAppToAFolder() {
        var moved: Pair<String, Long?>? = null
        folderApps(onMoveToFolder = { key, folder -> moved = key.packageName to folder })
        // Calendar's is the first app's menu; folders' menus are named for them.
        compose.onAllNodesWithContentDescription("More options")[0].performClick()
        compose.onNodeWithText("Move to folder").performClick()
        // The sheet's Travel, not the heading's.
        compose.onNode(hasText("Travel") and hasClickAction()).performClick()
        compose.waitForIdle()
        assertThat(moved).isEqualTo("com.example.app0" to travel.id)
    }

    @Test
    fun aFoldersMenu_renamesIt() {
        var renamed: Pair<Long, String>? = null
        folderApps(onRenameFolder = { id, name -> renamed = id to name })
        compose.onNodeWithContentDescription("Travel options").performClick()
        compose.onNodeWithText("Rename folder").performClick()
        compose.onNodeWithContentDescription("Folder name").performTextReplacement("Trips")
        compose.onNodeWithText("Save").performClick()
        compose.waitForIdle()
        assertThat(renamed).isEqualTo(travel.id to "Trips")
    }

    @Test
    fun aFoldersMenu_deletesIt_afterAsking() {
        var deleted: Long? = null
        folderApps(onDeleteFolder = { deleted = it })
        compose.onNodeWithContentDescription("Travel options").performClick()
        compose.onNodeWithText("Delete folder").performClick()
        assertThat(deleted).isNull()
        compose.onNodeWithText("Delete “Travel”?").assertExists()
        compose.onNodeWithText("Delete").performClick()
        assertThat(deleted).isEqualTo(travel.id)
    }

    @Test
    fun moveSheet_namesANewFolder_andMovesTheAppIntoIt() {
        var created: String? = null
        themed {
            MoveToFolderContent(
                folders = listOf(travel),
                current = null,
                onMove = {},
                onMoveToNew = { created = it },
                onCancel = {},
            )
        }
        compose.onNodeWithText("New folder").performClick()
        compose.onNodeWithText("Save").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Folder name").performTextReplacement("  Games ")
        compose.onNodeWithText("Save").performClick()
        assertThat(created).isEqualTo("  Games ")
    }

    @Test
    fun screenshot_apps_folders() {
        folderApps()
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_apps_folders.png")
    }

    @Test
    fun screenshot_moveToFolder() {
        themed {
            Box(Modifier.background(MaterialTheme.colorScheme.background)) {
                MoveToFolderContent(
                    folders = listOf(travel, empty),
                    current = travel.id,
                    onMove = {},
                    onMoveToNew = {},
                    onCancel = {},
                )
            }
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_move_to_folder.png")
    }

    @Test
    fun screenshot_folderName() {
        themed {
            FolderNameContent(
                "Rename folder",
                "Travel",
                onSave = {},
                onCancel = {},
                modifier = Modifier.background(MaterialTheme.colorScheme.background),
            )
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_folder_name.png")
    }
}

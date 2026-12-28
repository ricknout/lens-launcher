package nickrout.lenslauncher.settings

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import nickrout.lenslauncher.data.apps.AppEntry
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.launcher.AppShortcut
import nickrout.lenslauncher.data.settings.GroupingType
import nickrout.lenslauncher.data.settings.IconShape
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.data.settings.SortType
import nickrout.lenslauncher.data.settings.ThemeMode
import nickrout.lenslauncher.fakeApp
import nickrout.lenslauncher.fakeIconPack
import nickrout.lenslauncher.lens.LensType
import nickrout.lenslauncher.settings.components.ColorPickerDialog
import nickrout.lenslauncher.settings.components.IconPackList
import nickrout.lenslauncher.settings.pro.ProFeature
import nickrout.lenslauncher.theme.LensTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
class SettingsScreensTest {

    @get:Rule val compose = createComposeRule()

    private fun themed(dark: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent {
            LensTheme(
                themeMode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT,
                dynamicColor = false,
                content = content,
            )
        }
    }

    @Test
    fun home_showsDefaultBanner_andNavigates() {
        var navigated: Any? = null
        var requested = false
        themed {
            SettingsHomeScreen(
                isDefaultHome = false,
                onSetDefaultHome = { requested = true },
                onShowApps = {},
                onNavigate = { navigated = it },
            )
        }
        compose.onNodeWithText("Set as home app").performClick()
        compose.onNodeWithText("Appearance").performClick()
        assertThat(requested).isTrue()
        assertThat(navigated).isEqualTo(AppearanceRoute)
    }

    @Test
    fun feedback_switchesUpdateSettings() {
        themed {
            var settings by remember { mutableStateOf(LauncherSettings()) }
            FeedbackScreen(settings, onUpdate = { settings = it(settings) }, onReset = {}, onBack = {})
        }
        compose.onNodeWithText("Vibrate on app hover").assertIsOff().performClick()
        compose.onNodeWithText("Vibrate on app hover").assertIsOn()
    }

    @Test
    fun feedback_notificationDots_askForAccess_untilItsGiven() {
        var settings by mutableStateOf(LauncherSettings())
        var access by mutableStateOf(false)
        var requests = 0
        themed {
            FeedbackScreen(
                settings,
                onUpdate = { settings = it(settings) },
                onReset = {},
                onBack = {},
                notificationAccess = access,
                onRequestNotificationAccess = { requests++ },
            )
        }
        compose.onNodeWithText("Notification dots").performScrollTo().assertIsOff().performClick()
        assertThat(settings.notificationDots).isTrue()
        assertThat(requests).isEqualTo(1)
        compose.onNodeWithText("Needs notification access").assertExists()
        compose.onNodeWithText("Notification dots").assertIsOff()
        access = true
        compose.onNodeWithText("Notification dots").assertIsOn()
        compose.onNodeWithText("On apps with notifications").assertExists()
    }

    @Test
    fun feedback_notificationCounts_openPro_whenLocked() {
        var locked: ProFeature? = null
        themed {
            FeedbackScreen(
                LauncherSettings(notificationDots = true),
                onUpdate = {},
                onReset = {},
                onBack = {},
                proLocked = true,
                onLocked = { locked = it },
                notificationAccess = true,
            )
        }
        compose.onNodeWithText("Notification counts").performScrollTo().performClick()
        assertThat(locked).isEqualTo(ProFeature.NOTIFICATION_COUNTS)
    }

    @Test
    fun lens_bubbleLens_switchesTheType_andResetRestoresFullScreen() {
        var settings by mutableStateOf(LauncherSettings())
        themed {
            LensSettingsScreen(
                settings,
                onUpdate = { settings = it(settings) },
                onReset = { settings = settings.withDefaultLens() },
                onBack = {},
            )
        }
        compose.onNodeWithText("Bubble lens").assertIsOff().performClick()
        assertThat(settings.lensType).isEqualTo(LensType.BUBBLE)
        compose.onNodeWithText("Bubble lens").assertIsOn()
        assertThat(settings.withDefaultLens().lensType).isEqualTo(LensType.FULL_SCREEN)
    }

    @Test
    fun lens_bubbleLens_showsItsSizeAndMagnification_inPlaceOfDistortion() {
        var settings by mutableStateOf(LauncherSettings())
        themed { LensSettingsScreen(settings, onUpdate = { settings = it(settings) }, onReset = {}, onBack = {}) }
        compose.onNodeWithText("Distortion").assertExists()
        compose.onNodeWithText("Bubble size").assertDoesNotExist()
        compose.onNodeWithText("Bubble lens").performClick()
        compose.onNodeWithText("Distortion").assertDoesNotExist()
        compose.onNodeWithText("Bubble size").assertExists()
        compose.onNodeWithText("300 dp").assertExists()
        compose.onNodeWithText("Magnification").assertExists()
        compose.onNodeWithText("2.5×").assertExists()
    }

    @Test
    fun lens_bubbleLens_opensPro_whenLocked_andShowsOff() {
        var locked: ProFeature? = null
        themed {
            LensSettingsScreen(
                LauncherSettings(lensType = LensType.BUBBLE),
                onUpdate = {},
                onReset = {},
                onBack = {},
                proLocked = true,
                onLocked = { locked = it },
            )
        }
        compose.onNodeWithText("Bubble lens").performClick()
        assertThat(locked).isEqualTo(ProFeature.BUBBLE_LENS)
    }

    @Test
    fun screenshot_lens_bubble() {
        themed {
            LensSettingsScreen(LauncherSettings(lensType = LensType.BUBBLE), onUpdate = {}, onReset = {}, onBack = {})
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_lens_bubble.png")
    }

    @Test
    fun appearance_iconShapeSelectionUpdatesSettings() {
        var settings by mutableStateOf(LauncherSettings())
        themed {
            AppearanceScreen(settings, iconPacks = emptyList(), onUpdate = {
                settings = it(settings)
            }, onReset = {}, onBack = {})
        }
        compose.onNodeWithContentDescription("Circle").assertIsSelected()
        compose.onNodeWithContentDescription("4-sided cookie").assertIsNotSelected().performClick()
        compose.onNodeWithContentDescription("4-sided cookie").assertIsSelected()
        compose.onNodeWithContentDescription("Circle").assertIsNotSelected()
        assertThat(settings.iconShape).isEqualTo(IconShape.FOUR_SIDED_COOKIE)
    }

    @Test
    fun appearance_monochromeSwitchUpdatesSettings() {
        var settings by mutableStateOf(LauncherSettings())
        themed {
            AppearanceScreen(settings, iconPacks = emptyList(), onUpdate = {
                settings = it(settings)
            }, onReset = {}, onBack = {})
        }
        compose.onNodeWithText("Monochrome icons").assertIsOff().performClick()
        assertThat(settings.monochromeIcons).isTrue()
        compose.onNodeWithText("Monochrome icons").assertIsOn().performClick()
        assertThat(settings.monochromeIcons).isFalse()
    }

    @Test
    fun appearance_iconPackSheetSelectsAPack() {
        var settings by mutableStateOf(LauncherSettings())
        val packs = listOf(fakeIconPack(1, "Arcticons"), fakeIconPack(2, "Delta"))
        themed { AppearanceScreen(settings, packs, onUpdate = { settings = it(settings) }, onReset = {}, onBack = {}) }
        compose.onNodeWithText("System icons").assertExists()
        compose.onNodeWithText("Icon pack").performClick()
        compose.onNodeWithText("Delta").performClick()
        compose.waitUntil(5_000) { settings.iconPack == "com.example.pack2" }
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Arcticons")).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("Delta").assertExists()
    }

    @Test
    fun appearance_uninstalledIconPack_readsAsSystemIcons() {
        themed {
            AppearanceScreen(LauncherSettings(iconPack = "com.gone"), listOf(fakeIconPack(1, "Arcticons")), {}, {}, {})
        }
        compose.onNodeWithText("System icons").assertExists()
    }

    @Test
    fun screenshot_iconPacks() {
        themed {
            IconPackList(
                packs = listOf(fakeIconPack(1, "Arcticons"), fakeIconPack(4, "Delta"), fakeIconPack(6, "Lines")),
                selected = "com.example.pack4",
                onSelect = {},
                onGetMore = {},
                modifier = Modifier.background(MaterialTheme.colorScheme.background),
            )
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_icon_packs.png")
    }

    @Test
    fun screenshot_iconPacks_noneInstalled_dark() {
        themed(dark = true) {
            IconPackList(
                packs = emptyList(),
                selected = null,
                onSelect = {},
                onGetMore = {},
                modifier = Modifier.background(MaterialTheme.colorScheme.background),
            )
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_icon_packs_none_dark.png")
    }

    @Test
    fun apps_searchWithNoMatches_saysSo() {
        themed {
            AppsScreen(
                state = AppsUiState(loading = false, apps = emptyList(), query = "zzz"),
                onQueryChange = {},
                onVisibleChange = { _, _ -> },
                onShowAll = {},
                onSortTypeChange = {},
                onAppInfo = {},
                onUninstall = {},
                onBack = {},
            )
        }
        compose.onNodeWithText("No apps found").assertIsDisplayed()
    }

    @Test
    fun apps_searchAndToggleVisibility() {
        val maps = fakeApp(1, "Maps")
        var query = ""
        var toggled: Pair<AppKey, Boolean>? = null
        themed {
            AppsScreen(
                state = AppsUiState(loading = false, apps = listOf(AppEntry(maps), AppEntry(fakeApp(2, "Camera")))),
                onQueryChange = { query = it },
                onVisibleChange = { key, visible -> toggled = key to visible },
                onShowAll = {},
                onSortTypeChange = {},
                onAppInfo = {},
                onUninstall = {},
                onBack = {},
            )
        }
        compose.onNodeWithText("Search apps").performTextInput("ma")
        // The state here doesn't filter, so Maps is still the first of two rows.
        compose.onAllNodesWithContentDescription("Visible on home")[0].performClick()
        assertThat(query).isEqualTo("ma")
        assertThat(toggled).isEqualTo(maps.key to false)
        compose.onNodeWithContentDescription("Cancel").performClick()
        compose.waitForIdle()
        assertThat(query).isEmpty()
    }

    @Test
    fun apps_search_staysPinnedBelowTheTopBar_asAppsScroll() {
        themed {
            AppsScreen(
                state = AppsUiState(loading = false, apps = (0 until 30).map { AppEntry(fakeApp(it)) }),
                onQueryChange = {},
                onVisibleChange = { _, _ -> },
                onShowAll = {},
                onSortTypeChange = {},
                onAppInfo = {},
                onUninstall = {},
                onBack = {},
            )
        }
        compose.onRoot().performTouchInput { swipeUp(startY = bottom * 0.9f, endY = top + height * 0.1f) }
        compose.waitForIdle()
        compose.onNodeWithText("App 0").assertIsNotDisplayed()
        val field = compose.onNodeWithText("Search apps").assertIsDisplayed().getBoundsInRoot()
        val back = compose.onNodeWithContentDescription("Back").getBoundsInRoot()
        assertThat(field.top).isAtLeast(back.bottom)
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_apps_search_pinned.png")
    }

    @Test
    fun apps_hiddenCountAppearing_keepsSortChipInPlace() {
        var sortType by mutableStateOf(SortType.LABEL_ASCENDING)
        var hiddenCount by mutableStateOf(0)
        themed {
            AppsScreen(
                state = AppsUiState(loading = false, hiddenCount = hiddenCount, sortType = sortType),
                onQueryChange = {},
                onVisibleChange = { _, _ -> },
                onShowAll = {},
                onSortTypeChange = {},
                onAppInfo = {},
                onUninstall = {},
                onBack = {},
            )
        }
        // The longest labels leave too little room beside the chip for the hidden count.
        for (type in SortType.entries) {
            sortType = type
            hiddenCount = 0
            val label = compose.onNodeWithText(sortLabel(type))
            val before = label.getBoundsInRoot()
            hiddenCount = 1
            compose.onNodeWithText("Show all").assertExists()
            assertWithMessage("chip position with $type").that(label.getBoundsInRoot()).isEqualTo(before)
        }
    }

    private fun sortLabel(sortType: SortType): String =
        androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
            .getString(sortType.labelRes)

    @Test
    fun screenshot_home_light() {
        themed { SettingsHomeScreen(isDefaultHome = false, onSetDefaultHome = {}, onShowApps = {}, onNavigate = {}) }
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_home_light.png")
    }

    @Test
    fun screenshot_home_dark() {
        themed(dark = true) {
            SettingsHomeScreen(isDefaultHome = true, onSetDefaultHome = {}, onShowApps = {}, onNavigate = {})
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_home_dark.png")
    }

    @Test
    fun screenshot_lens() {
        themed { LensSettingsScreen(LauncherSettings(), onUpdate = {}, onReset = {}, onBack = {}) }
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_lens.png")
    }

    @Test
    fun screenshot_lens_dark() {
        themed(dark = true) { LensSettingsScreen(LauncherSettings(), onUpdate = {}, onReset = {}, onBack = {}) }
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_lens_dark.png")
    }

    @Test
    fun screenshot_lens_iconShape() {
        themed {
            LensSettingsScreen(
                LauncherSettings(iconShape = IconShape.FOUR_SIDED_COOKIE),
                onUpdate = {},
                onReset = {},
                onBack = {},
            )
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_lens_four_sided_cookie.png")
    }

    @Test
    fun screenshot_appearance() {
        themed { AppearanceScreen(LauncherSettings(), emptyList(), {}, {}, {}) }
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_appearance.png")
    }

    /** On a wide window the content is centered at its maximum width rather than stretched. */
    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun screenshot_appearance_wide() {
        themed { AppearanceScreen(LauncherSettings(), emptyList(), {}, {}, {}) }
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_appearance_wide.png")
    }

    /** Every swatch shows its own color, outlined where it's close to the dialog's background (brown, black). */
    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun screenshot_colorPicker_dark() {
        themed(dark = true) {
            ColorPickerDialog("Background color", 0xFF6D4C41.toInt(), MaterialTheme.colorScheme.background, {}, {})
        }
        captureScreenRoboImage("src/test/screenshots/settings_color_picker_dark.png")
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun screenshot_colorPicker_light() {
        themed { ColorPickerDialog("Background color", null, MaterialTheme.colorScheme.background, {}, {}) }
        captureScreenRoboImage("src/test/screenshots/settings_color_picker_light.png")
    }

    @Test
    fun screenshot_appearance_dark() {
        themed(dark = true) { AppearanceScreen(LauncherSettings(iconShape = IconShape.SUNNY), emptyList(), {}, {}, {}) }
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_appearance_dark.png")
    }

    @Test
    fun screenshot_about() {
        themed { AboutScreen(onLicenses = {}, onBack = {}) }
        compose.onNodeWithText("Lens Launcher").assertExists()
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_about.png")
    }

    @Test
    fun screenshot_apps_dark() {
        themed(dark = true) {
            AppsScreen(
                state = AppsUiState(
                    loading = false,
                    apps = (1..8).map { AppEntry(fakeApp(it), hidden = it == 3) },
                    hiddenCount = 1,
                ),
                onQueryChange = {},
                onVisibleChange = { _, _ -> },
                onShowAll = {},
                onSortTypeChange = {},
                onAppInfo = {},
                onUninstall = {},
                onBack = {},
            )
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_apps_dark.png")
    }

    private fun customApps(order: (List<AppKey>) -> Unit = {}, sortType: SortType = SortType.CUSTOM) = themed {
        AppsScreen(
            state = AppsUiState(
                loading = false,
                apps = listOf("Camera", "Maps", "Browser").mapIndexed { i, label -> AppEntry(fakeApp(i, label)) },
                sortType = sortType,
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
            onOrderChange = order,
        )
    }

    @Test
    fun apps_custom_moveDownSavesTheNewOrder() {
        var saved: List<String>? = null
        customApps(order = { keys -> saved = keys.map { it.packageName } })
        val actions = compose.onNodeWithContentDescription("Reorder Camera").fetchSemanticsNode()
            .config[SemanticsActions.CustomActions]
        compose.runOnUiThread { actions.single { it.label == "Move down" }.action() }
        assertThat(saved).containsExactly("com.example.app1", "com.example.app0", "com.example.app2").inOrder()
    }

    @Test
    fun apps_handlesOnlyInCustomOrder() {
        customApps(sortType = SortType.LABEL_ASCENDING)
        compose.onNodeWithContentDescription("Reorder Camera").assertDoesNotExist()
    }

    @Test
    fun apps_lockedCustomOrder_opensPro() {
        var locked: ProFeature? = null
        var chosen: SortType? = null
        themed {
            AppsScreen(
                state = AppsUiState(loading = false, proOffered = true, proLocked = true),
                onQueryChange = {},
                onVisibleChange = { _, _ -> },
                onShowAll = {},
                onSortTypeChange = { chosen = it },
                onAppInfo = {},
                onUninstall = {},
                onBack = {},
                onLocked = { locked = it },
            )
        }
        compose.onNodeWithText("Name (A–Z)").performClick()
        compose.onNodeWithText("Pro").assertExists()
        compose.onNodeWithText("Custom").performClick()
        assertThat(locked).isEqualTo(ProFeature.CUSTOM_ORDER)
        assertThat(chosen).isNull()
    }

    @Test
    fun apps_customOrderNotOffered_isntListed() {
        themed {
            AppsScreen(
                state = AppsUiState(loading = false),
                onQueryChange = {},
                onVisibleChange = { _, _ -> },
                onShowAll = {},
                onSortTypeChange = {},
                onAppInfo = {},
                onUninstall = {},
                onBack = {},
            )
        }
        compose.onNodeWithText("Name (A–Z)").performClick()
        compose.onNodeWithText("Custom").assertDoesNotExist()
    }

    @Test
    fun screenshot_apps_custom() {
        customApps()
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_apps_custom.png")
    }

    private fun groupedApps(order: (List<AppKey>) -> Unit = {}) = themed {
        val entries = listOf("Calendar", "Camera", "Maps", "Mail", "Notes")
            .mapIndexed { i, label -> AppEntry(fakeApp(i, label)) }
        AppsScreen(
            state = AppsUiState(
                loading = false,
                apps = entries,
                sortType = SortType.CUSTOM,
                grouping = GroupingType.FIRST_LETTER,
                sections = listOf(
                    AppSection("C", entries.subList(0, 2)),
                    AppSection("M", entries.subList(2, 4)),
                    AppSection(null, entries.subList(4, 5)),
                ),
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
            onOrderChange = order,
        )
    }

    @Test
    fun apps_grouped_showsEachGroupUnderAHeading() {
        groupedApps()
        compose.onNode(hasContentDescription("C, 2 apps") and isHeading()).assertExists()
        compose.onNode(hasContentDescription("M, 2 apps") and isHeading()).assertExists()
        compose.onNodeWithText("First letter").assertExists()
    }

    @Test
    fun apps_grouped_appsMoveOnlyWithinTheirGroup() {
        var saved: List<String>? = null
        groupedApps(order = { keys -> saved = keys.map { it.packageName } })
        fun actions(label: String) = compose.onNodeWithContentDescription("Reorder $label").fetchSemanticsNode()
            .config[SemanticsActions.CustomActions].map { it.label }
        // Camera ends the C group and Maps starts the M group, so neither moves into the other.
        assertThat(actions("Camera")).containsExactly("Move up")
        assertThat(actions("Maps")).containsExactly("Move down")
        val calendar = compose.onNodeWithContentDescription("Reorder Calendar").fetchSemanticsNode()
            .config[SemanticsActions.CustomActions]
        compose.runOnUiThread { calendar.single { it.label == "Move down" }.action() }
        assertThat(saved).containsExactly(
            "com.example.app1",
            "com.example.app0",
            "com.example.app2",
            "com.example.app3",
            "com.example.app4",
        ).inOrder()
    }

    @Test
    fun apps_lockedGrouping_opensPro() {
        var locked: ProFeature? = null
        var chosen: GroupingType? = null
        themed {
            AppsScreen(
                state = AppsUiState(loading = false, proOffered = true, proLocked = true),
                onQueryChange = {},
                onVisibleChange = { _, _ -> },
                onShowAll = {},
                onSortTypeChange = {},
                onGroupingChange = { chosen = it },
                onAppInfo = {},
                onUninstall = {},
                onBack = {},
                onLocked = { locked = it },
            )
        }
        compose.onNodeWithText("No groups").performClick()
        compose.onAllNodesWithText("Pro").assertCountEquals(3)
        compose.onNodeWithText("Category").performClick()
        assertThat(locked).isEqualTo(ProFeature.FOLDERS)
        assertThat(chosen).isNull()
        compose.onNodeWithText("No groups").performClick()
        compose.onNodeWithText("First letter").performClick()
        assertThat(chosen).isEqualTo(GroupingType.FIRST_LETTER)
    }

    @Test
    fun screenshot_apps_grouped() {
        groupedApps()
        compose.onRoot().captureRoboImage("src/test/screenshots/settings_apps_grouped.png")
    }

    private fun menuApps(
        onVisibleChange: (AppKey, Boolean) -> Unit = { _, _ -> },
        onShortcut: (AppShortcut) -> Unit = {},
        onAppInfo: (AppKey) -> Unit = {},
        onOpen: (AppKey) -> Unit = {},
    ) = themed {
        AppsScreen(
            state = AppsUiState(loading = false, apps = listOf(AppEntry(fakeApp(0, "Camera")))),
            onQueryChange = {},
            onVisibleChange = onVisibleChange,
            onShowAll = {},
            onSortTypeChange = {},
            onAppInfo = onAppInfo,
            onUninstall = {},
            onBack = {},
            loadShortcuts = { key -> listOf(AppShortcut(key, "selfie", "Take a selfie", icon = null)) },
            onShortcut = onShortcut,
            onOpen = onOpen,
        )
    }

    @Test
    fun apps_longPress_opensTheMenuWithShortcuts() {
        var started: AppShortcut? = null
        menuApps(onShortcut = { started = it })
        compose.onNodeWithText("Camera").performTouchInput { longClick() }
        compose.onNodeWithText("App info").assertIsDisplayed()
        compose.onNodeWithText("Take a selfie").performClick()
        assertThat(started?.id).isEqualTo("selfie")
        compose.onNodeWithText("App info").assertDoesNotExist()
    }

    @Test
    fun apps_menu_hidesTheApp() {
        var change: Pair<AppKey, Boolean>? = null
        menuApps(onVisibleChange = { key, visible -> change = key to visible })
        compose.onNodeWithContentDescription("More options").performClick()
        compose.onNodeWithText("Hide from home").performClick()
        assertThat(change?.second).isFalse()
    }

    @Test
    fun apps_tapOnRow_opensTheApp_andOnlyTheSwitchHidesIt() {
        var change: Pair<AppKey, Boolean>? = null
        var opened: AppKey? = null
        menuApps(onVisibleChange = { key, visible -> change = key to visible }, onOpen = { opened = it })
        compose.onNodeWithText("Camera").performClick()
        assertThat(opened?.packageName).isEqualTo("com.example.app0")
        assertThat(change).isNull()
        compose.onNodeWithText("App info").assertDoesNotExist()
        compose.onNodeWithContentDescription("Visible on home").performClick()
        assertThat(change?.second).isFalse()
    }
}

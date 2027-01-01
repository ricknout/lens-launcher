package nickrout.lenslauncher.store

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Bitmap.CompressFormat
import android.hardware.display.DisplayManager
import android.os.Process
import android.os.SystemClock
import android.os.UserManager
import android.util.Log
import android.view.Display
import android.view.InputDevice
import android.view.MotionEvent
import android.widget.EditText
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import androidx.test.services.storage.TestStorage
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import dagger.hilt.android.EntryPointAccessors
import java.time.LocalTime
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import nickrout.lenslauncher.data.apps.HomeNode
import nickrout.lenslauncher.data.notifications.BadgeNotification
import nickrout.lenslauncher.data.notifications.badgeKey
import nickrout.lenslauncher.data.pro.ProState
import nickrout.lenslauncher.data.settings.GroupingType
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.data.widgets.HomeWidget
import nickrout.lenslauncher.data.widgets.WidgetRepository
import nickrout.lenslauncher.home.HomeIndicatorHeight
import nickrout.lenslauncher.lens.LensEngine
import nickrout.lenslauncher.lens.LensInsets
import nickrout.lenslauncher.lens.groupPanel
import nickrout.lenslauncher.lens.toLensStyle
import nickrout.lenslauncher.settings.TYPICAL_HOME_ITEM_COUNT
import nickrout.lenslauncher.ui.SettingsActivity
import nickrout.lenslauncher.widgets.WidgetHost
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Google Play screenshots, also shown in the README: Lens Launcher running as home on an emulator, with the apps,
 * widgets, wallpaper and system bars it has, the same eight screens at each of Play's three device sizes.
 * `./gradlew :app:recordStoreScreenshots` runs this on one managed emulator per size ([StoreSize]) and copies the
 * images into the folders Gradle Play Publisher uploads from; promote.yml uploads whichever sets changed on each
 * release. The status bar is in demo mode, at the emulator's own time so it agrees with the clock widget. The images
 * change each time they're recorded, so CI doesn't compare them: record them, look at them and commit them when a
 * screen changes.
 */
@RunWith(AndroidJUnit4::class)
class StoreScreenshots {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context: Context = instrumentation.targetContext
    private val app = EntryPointAccessors.fromApplication(context, StoreScreenshotsEntryPoint::class.java)

    /** The Play size this emulator renders, told apart by its screen. */
    private lateinit var size: StoreSize

    @Before
    fun setUp() {
        // Play's tablet emulator starts in landscape, and every screenshot is portrait.
        device.setOrientationPortrait()
        val display = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        val sides = listOf(display.mode.physicalWidth, display.mode.physicalHeight).sorted()
        size = StoreSize.entries.firstOrNull { it.widthPx == sides[0] && it.heightPx == sides[1] }
            ?: error("No Play size is ${sides[0]}x${sides[1]}: run recordStoreScreenshots")
        shell("cmd role add-role-holder android.app.role.HOME ${context.packageName}")
        shell("appwidget grantbind --package ${context.packageName} --user 0")
        // The 7-inch profile has a hardware keyboard, which would otherwise hide the on-screen one in search.
        shell("settings put secure show_ime_with_hard_keyboard 1")
        demoStatusBar()
        runBlocking {
            app.debugPro().setPro(true)
            app.debugPro().state.first { it == ProState.PRO }
            placeWidgets(app.widgets())
        }
    }

    @Test
    fun home_1() {
        home(pro = false)
        capture("1-home")
    }

    @Test
    fun homeLens_2() {
        home(pro = false)
        // Long enough for the lens's bounce to settle.
        restOn(LENS_TARGET, restMs = 1_500)
        capture("2-home_lens")
        release()
    }

    @Test
    fun homeGroup_3() {
        home(pro = false, grouping = GroupingType.FIRST_LETTER, monochrome = true)
        // Past the hold delay, so the group opens under the finger, which then moves onto an app inside it.
        restOn(GROUP_TARGET, restMs = 2_000)
        val (x, y) = restingCenter(GROUP_TARGET, inGroup = true)
        moveTo(x, y)
        // Long enough for the app under the finger to grow.
        SystemClock.sleep(SETTLE_MS)
        capture("3-home_group")
        release()
    }

    @Test
    fun settingsLens_4() {
        // The emulators have about 20 apps, so the preview would show only a few; this shows a typical phone's.
        app.lensPreviewDensity().homeItemCount.value = TYPICAL_HOME_ITEM_COUNT
        settings()
        tap(By.text("Lens"), shows = By.text("Icon size"))
        settle()
        capture("4-settings_lens")
        app.lensPreviewDensity().homeItemCount.value = null
    }

    @Test
    fun settingsAppearance_5() {
        settings()
        tap(By.text("Appearance"), shows = By.text("Icon shape"))
        settle()
        capture("5-settings_appearance")
    }

    @Test
    fun homeWidgets_6() {
        home(pro = true)
        homePage("Widgets")
        // Long enough for the widgets to load what they show.
        SystemClock.sleep(WIDGETS_LOADED_MS)
        capture("6-home_widgets")
    }

    @Test
    fun homeAppMenu_7() {
        home(pro = true, notifications = NOTIFICATIONS)
        // Past the hold delay, and long enough for the lens and then the menu to settle.
        restOn(MENU_TARGET, restMs = 3_000)
        capture("7-home_app_menu")
        release()
    }

    @Test
    fun homeSearch_8() {
        home(pro = true)
        tap(By.desc("Search apps"), shows = By.clazz(EditText::class.java))
        shell("input text $SEARCH_QUERY")
        // Long enough for the keyboard and the results to settle.
        SystemClock.sleep(KEYBOARD_MS)
        capture("8-home_search")
    }

    /**
     * Goes home on its lens page, as a free user has it, or with Pro's widgets page, bottom menu and app menu, which
     * are all on for [pro]. Icons are [monochrome] or in color, and the apps named in [notifications] show those
     * counts (a Pro feature), as though they had that many: the emulator's apps have none of their own.
     */
    private fun home(
        pro: Boolean,
        grouping: GroupingType = GroupingType.NONE,
        monochrome: Boolean = false,
        notifications: Map<String, Int> = emptyMap(),
    ) {
        runBlocking {
            app.settings().update {
                LauncherSettings(
                    iconSizeDp = size.homeIconSizeDp,
                    grouping = grouping,
                    showNewAppTag = false,
                    lensAppMenu = pro,
                    widgetsPage = pro,
                    searchButton = pro,
                    settingsButton = pro,
                    googleButton = pro,
                    monochromeIcons = monochrome,
                    notificationDots = notifications.isNotEmpty(),
                    notificationCounts = notifications.isNotEmpty(),
                )
            }
        }
        showNotifications(notifications)
        device.pressHome()
        device.wait(Until.hasObject(By.pkg(context.packageName)), WAIT_MS)
        // Home draws its apps once they've loaded, which takes a moment on a freshly started emulator.
        runBlocking { app.apps().homeNodes.filterNotNull().first() }
        if (pro) homePage("Lens")
        settle()
        // Monochrome icons are rendered again once the setting changes, which takes longer than showing them.
        SystemClock.sleep(if (monochrome) MONOCHROME_SHOWN_MS else APPS_SHOWN_MS)
    }

    /** Gives each app named in [counts] that many notifications, and every other app none. */
    private fun showNotifications(counts: Map<String, Int>) {
        val entries = runBlocking { app.apps().homeNodes.filterNotNull().first() }.flatMap { node ->
            when (node) {
                is HomeNode.App -> listOf(node.entry)
                is HomeNode.Group -> node.apps
            }
        }
        val notifications = counts.flatMap { (label, count) ->
            val entry = entries.firstOrNull { it.app.label == label }
            if (entry == null) Log.w(TAG, "No app called $label on this emulator")
            listOfNotNull(entry).map {
                BadgeNotification(
                    key = it.app.key.badgeKey,
                    canShowBadge = true,
                    isGroupSummary = false,
                    isOngoing = false,
                    channelId = null,
                    hasContent = true,
                    number = count,
                )
            }
        }
        app.notificationBadges().update(notifications)
    }

    /** Taps the bottom menu's pill for the home page [label] ("Lens" or "Widgets"), not an app of that name. */
    private fun homePage(label: String) {
        val menuTop = device.displayHeight * BOTTOM_MENU_FRACTION
        device.findObjects(By.desc(label)).firstOrNull { it.visibleBounds.top > menuTop }?.click()
        settle()
    }

    /** Opens settings at its first page. */
    private fun settings() {
        context.startActivity(
            Intent(context, SettingsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        )
        find(By.text("Appearance"))
        settle()
    }

    private var touchDownTime = 0L
    private var touchAt = 0f to 0f

    /** Touches down near the app [label] on the home grid and rests on it for [restMs], the lens risen beneath. */
    private fun restOn(label: String, restMs: Long) {
        val (x, y) = restingCenter(label)
        touchDownTime = SystemClock.uptimeMillis()
        touch(MotionEvent.ACTION_DOWN, x - TOUCH_APPROACH_PX, y - TOUCH_APPROACH_PX)
        SystemClock.sleep(TOUCH_STEP_MS)
        touch(MotionEvent.ACTION_MOVE, x - TOUCH_APPROACH_PX / 3, y - TOUCH_APPROACH_PX / 3)
        SystemClock.sleep(TOUCH_STEP_MS)
        touch(MotionEvent.ACTION_MOVE, x, y)
        SystemClock.sleep(restMs)
    }

    /** Moves the touch [restOn] made to [x], [y], in steps as a finger would. */
    private fun moveTo(x: Float, y: Float) {
        val (fromX, fromY) = touchAt
        for (step in 1..TOUCH_STEPS) {
            touch(
                MotionEvent.ACTION_MOVE,
                fromX + (x - fromX) * step / TOUCH_STEPS,
                fromY + (y - fromY) * step / TOUCH_STEPS,
            )
            SystemClock.sleep(TOUCH_STEP_MS)
        }
    }

    /** Lets go of the touch [restOn] made, cancelling it, then goes home again for the next screenshot. */
    private fun release() {
        touch(MotionEvent.ACTION_CANCEL, touchAt.first, touchAt.second)
        device.pressHome()
    }

    /**
     * Where the app [label] sits on the home grid before the lens rises, or the group it's in, worked out as home does:
     * from its place in the lens's order and the lens engine, with home's insets. With [inGroup], it's where the app
     * sits in its group's open panel instead. (The grid's apps are only in the accessibility tree while TalkBack is
     * on, so they can't be found by name.)
     */
    private fun restingCenter(label: String, inGroup: Boolean = false): Pair<Float, Float> {
        val nodes = runBlocking { app.apps().homeNodes.filterNotNull().first() }
        fun HomeNode.apps() = when (this) {
            is HomeNode.App -> listOf(entry)
            is HomeNode.Group -> apps
        }
        val index = nodes.indexOfFirst { node -> node.apps().any { it.app.label == label } }
        check(index >= 0) { "No app called $label on this emulator" }
        val group = nodes[index] as? HomeNode.Group
        check(!inGroup || group != null) { "$label isn't in a group" }
        val settings = runBlocking { app.settings().settings.first() }
        var center = 0f to 0f
        instrumentation.runOnMainSync {
            val home = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).single()
            val root = home.window.decorView
            val insets = checkNotNull(ViewCompat.getRootWindowInsets(root))
                .getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val density = home.resources.displayMetrics.density
            // Home's bottom menu shows with any of Pro's pages or buttons, and raises the grid's bottom edge.
            val menu = if (settings.widgetsPage || settings.googleButton || settings.searchButton ||
                settings.settingsButton
            ) {
                HomeIndicatorHeight.value * density
            } else {
                0f
            }
            val engine = LensEngine()
            val screen = IntSize(root.width, root.height)
            val lensInsets = LensInsets(
                left = insets.left.toFloat(),
                top = insets.top.toFloat(),
                right = insets.right.toFloat(),
                bottom = insets.bottom + menu,
            )
            engine.compute(
                nodes.size,
                screen,
                lensInsets,
                settings.iconSizeDp * density,
                null,
                0f,
                // Colors don't move icons, so any scheme gives the same layout.
                settings.toLensStyle(darkColorScheme()),
            )
            val rect = if (inGroup && group != null) {
                val panel = groupPanel(index, group.apps.size, engine.rect(index), screen, lensInsets, Density(density))
                panel.icons[group.apps.indexOfFirst { it.app.label == label }]
            } else {
                engine.rect(index)
            }
            center = rect.center.x to rect.center.y
        }
        return center
    }

    private fun touch(action: Int, x: Float, y: Float) {
        touchAt = x to y
        val event = MotionEvent.obtain(touchDownTime, SystemClock.uptimeMillis(), action, x, y, 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        instrumentation.uiAutomation.injectInputEvent(event, true)
        event.recycle()
    }

    /** Saves the whole screen, system bars and keyboard included, as [name] in this size's folder. */
    private fun capture(name: String) {
        val image: Bitmap = instrumentation.uiAutomation.takeScreenshot()
            ?: error("The screenshot for $name failed")
        TestStorage().openOutputFile("${size.folder}/$name.png").use { image.compress(CompressFormat.PNG, 100, it) }
    }

    /** Taps what [selector] finds, once it shows, then waits until what [shows] finds is on screen. */
    private fun tap(selector: BySelector, shows: BySelector) {
        find(selector).click()
        find(shows)
        settle()
    }

    private fun find(selector: BySelector) =
        checkNotNull(device.wait(Until.findObject(selector), WAIT_MS)) { "Nothing on screen matches $selector" }

    private fun settle() {
        device.waitForIdle()
        SystemClock.sleep(SETTLE_MS)
    }

    private fun shell(command: String) {
        instrumentation.uiAutomation.executeShellCommand(command).close()
        SystemClock.sleep(SHELL_MS)
    }

    /** A clean status bar: full Wi-Fi and battery, no mobile signal or notifications, and the emulator's own time. */
    private fun demoStatusBar() {
        shell("settings put global sysui_demo_allowed 1")
        val now = LocalTime.now()
        listOf(
            // Left first, in case an earlier test left it on: entering again can fail.
            "exit",
            "enter",
            "clock -e hhmm %02d%02d".format(now.hour, now.minute),
            "battery -e level 100 -e plugged false",
            "network -e wifi show -e level 4 -e fully true",
            "network -e mobile hide",
            "notifications -e visible false",
            // System UI can drop the first Wi-Fi command it's sent, leaving no Wi-Fi icon, so it's sent again.
            "network -e wifi show -e level 4 -e fully true",
        ).forEach {
            shell("am broadcast -a com.android.systemui.demo -e command $it")
            // System UI takes a moment to enter demo mode, and drops what it's sent before then.
            if (it == "enter") SystemClock.sleep(DEMO_MODE_MS)
        }
    }

    /**
     * Fills the widgets page with [WIDGETS], each the first of its choices the emulator has, replacing what the last
     * run placed. Widgets that need setting up first are skipped.
     */
    private suspend fun placeWidgets(widgets: WidgetRepository) {
        val host = AppWidgetHost(context, WidgetHost.HOST_ID)
        widgets.widgets.first().forEach {
            host.deleteAppWidgetId(it.id)
            widgets.remove(it.id)
        }
        val manager = AppWidgetManager.getInstance(context)
        val installed = manager.installedProviders.filter { it.configure == null || it.configurationOptional }
        val serial = context.getSystemService(UserManager::class.java).getSerialNumberForUser(Process.myUserHandle())
        WIDGETS.forEach { slot ->
            val info = slot.choices.firstNotNullOfOrNull { choice -> installed.firstOrNull { it.provider == choice } }
            if (info == null) {
                Log.w(TAG, "None of ${slot.choices.toList()} is on this emulator")
                return@forEach
            }
            val id = host.allocateAppWidgetId()
            if (manager.bindAppWidgetIdIfAllowed(id, info.provider)) {
                val columns = if (slot.fullWidth) size.widgetColumns else size.widgetColumns / 2
                widgets.add(HomeWidget(id, columns, slot.rows, info.provider, serial))
                Log.i(TAG, "Placed ${info.provider.flattenToShortString()} as $id")
            } else {
                Log.w(TAG, "Couldn't bind ${info.provider.flattenToShortString()}")
                host.deleteAppWidgetId(id)
            }
        }
    }

    private val AppWidgetProviderInfo.configurationOptional: Boolean
        get() = widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL != 0

    /** A place on the widgets page: the first of [choices] the emulator has, full or half width, [rows] tall. */
    private class WidgetSlot(val fullWidth: Boolean, val rows: Int, vararg val choices: ComponentName)

    private companion object {
        const val LENS_TARGET = "Maps"

        /** An app with shortcuts of its own, so its menu shows them above its actions. */
        const val MENU_TARGET = "Chrome"

        /** In the C group with Calendar, Camera, Clock and Contacts, as Play's emulator images have them. */
        const val GROUP_TARGET = "Chrome"
        const val TOUCH_STEPS = 6

        /** Counts on Chrome, beside its menu, and on apps around it, as they'd plausibly have. */
        val NOTIFICATIONS = mapOf("Chrome" to 2, "Play Store" to 3, "Photos" to 1, "Drive" to 1, "Gmail" to 12)
        const val SEARCH_QUERY = "Ca"

        /** How far up and left of the app a touch starts, so the lens rises as it moves onto the app. */
        const val TOUCH_APPROACH_PX = 60f
        const val TOUCH_STEP_MS = 50L
        const val SETTLE_MS = 1_500L
        const val SHELL_MS = 200L
        const val KEYBOARD_MS = 2_500L
        const val APPS_SHOWN_MS = 1_500L
        const val MONOCHROME_SHOWN_MS = 4_000L
        const val WIDGETS_LOADED_MS = 5_000L
        const val TAG = "StoreScreenshots"
        const val DEMO_MODE_MS = 1_000L
        const val WAIT_MS = 20_000L

        /** Home's bottom menu sits in the bottom tenth of the screen. */
        const val BOTTOM_MENU_FRACTION = 0.9f

        const val CLOCK = "com.google.android.deskclock"
        const val SEARCH = "com.google.android.googlequicksearchbox"
        const val MAPS = "com.google.android.apps.maps"
        const val CHROME = "com.android.chrome"
        const val WELLBEING = "com.google.android.apps.wellbeing"
        const val YOUTUBE = "com.google.android.youtube"

        /**
         * Google's search bar, Maps' traffic (or YouTube's shortcuts, as Maps offers it only once opened), Chrome's
         * dino and screen time side by side: widgets an emulator has that show something without an account or
         * setting up first.
         */
        val WIDGETS = listOf(
            WidgetSlot(
                fullWidth = true,
                rows = 1,
                ComponentName(SEARCH, "com.google.android.googlequicksearchbox.SearchWidgetProvider"),
            ),
            WidgetSlot(
                fullWidth = true,
                rows = 2,
                ComponentName(MAPS, "com.google.android.apps.gmm.widget.traffic.TrafficWidgetProvider"),
                ComponentName(YOUTUBE, "com.google.android.apps.youtube.app.widget.YtQuickActionsWidgetProvider"),
            ),
            WidgetSlot(
                fullWidth = false,
                rows = 2,
                ComponentName(
                    CHROME,
                    "org.chromium.chrome.browser.quickactionsearchwidget." +
                        "QuickActionSearchWidgetProvider\$QuickActionSearchWidgetProviderDino",
                ),
            ),
            WidgetSlot(
                fullWidth = false,
                rows = 2,
                ComponentName(
                    WELLBEING,
                    "com.google.android.apps.wellbeing.widget.screentime.ScreenTimeWidgetProviderReceiver_Receiver",
                ),
                ComponentName(CLOCK, "com.android.alarmclock.StopwatchAppWidgetProvider"),
            ),
        )
    }
}

/**
 * Play's three device sizes, each rendered on its own managed emulator (in app/build.gradle.kts) whose screen is
 * exactly that size in pixels, with the folder Play Publisher uploads it from.
 */
private enum class StoreSize(
    val widthPx: Int,
    val heightPx: Int,
    val folder: String,
    val homeIconSizeDp: Float,
    /** The widgets page's columns at this size ([WidgetLayout.columnsFor]). */
    val widgetColumns: Int,
) {
    PHONE(1080, 2160, "phone-screenshots", homeIconSizeDp = 32f, widgetColumns = 4),
    SEVEN_INCH_TABLET(1200, 1920, "tablet-screenshots", homeIconSizeDp = 32f, widgetColumns = 6),
    TEN_INCH_TABLET(1600, 2560, "large-tablet-screenshots", homeIconSizeDp = 40f, widgetColumns = 8),
}

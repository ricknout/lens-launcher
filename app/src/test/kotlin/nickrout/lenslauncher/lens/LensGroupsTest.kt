package nickrout.lenslauncher.lens

import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import nickrout.lenslauncher.CrossPlatformOptions
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.settings.ThemeMode
import nickrout.lenslauncher.fakeApp
import nickrout.lenslauncher.theme.LensTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Groups on the lens: holding or tapping one opens its panel and its own lens, all in one gesture. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class LensGroupsTest {

    @get:Rule val compose = createComposeRule()

    private fun app(i: Int, label: String = "App $i") = fakeApp(i).let { LensItem(it.key, label, it.icon) }

    private val travel = (0 until 6).map { app(100 + it, "Inside $it") }
    private val pair = (0 until 2).map { app(200 + it, "Pair $it") }

    /** 24 places: apps, with the Travel group at [GROUP] and a two-app group at 20. */
    private val items = (0 until 24).map { i ->
        when (i) {
            GROUP -> travel.first().copy(label = "Travel", children = travel)
            20 -> pair.first().copy(label = "Pairs", children = pair)
            else -> app(i)
        }
    }

    private val style = LensStyle(
        iconSize = 36.dp,
        scaleFactor = 2.5f,
        backgroundColor = Color(0xFF263238),
        groupColor = Color(0xFFF8F9FF),
        groupContentColor = Color(0xFF001A41),
    )
    private val launched = mutableListOf<String>()
    private val ran = mutableListOf<String>()

    private fun setContent(holdDelayMs: Int? = null, items: List<LensItem> = this.items) {
        compose.setContent {
            LensTheme(ThemeMode.LIGHT, dynamicColor = false) {
                LensGrid(
                    items = items,
                    style = style,
                    onLaunch = { item, _ -> launched += item.label },
                    modifier = Modifier.size(360.dp, 640.dp).testTag("lens"),
                    holdDelayMs = holdDelayMs,
                    groupDelayMs = 500,
                    loadMenu = { item ->
                        listOf("App info", "Hide from home").map { label ->
                            LensMenuEntry(label, symbol = R.drawable.ic_info) { ran += "$label: ${item.label}" }
                        }
                    },
                )
            }
        }
    }

    private val size: IntSize
        get() = compose.density.density.let { IntSize((360 * it).toInt(), (640 * it).toInt()) }

    private val iconPx: Float get() = 36 * compose.density.density

    /** Center of the top lens's item [index] at rest. */
    private fun topCenter(index: Int): Offset {
        val engine = LensEngine()
        engine.compute(items.size, size, LensInsets(), iconPx, null, 0f, style)
        return engine.rect(index).center
    }

    /** The panel of the group at [group], as it opens from where the group rests. */
    private fun panel(group: Int = GROUP): GroupPanel {
        val engine = LensEngine()
        engine.compute(items.size, size, LensInsets(), iconPx, null, 0f, style)
        return groupPanel(group, items[group].children!!.size, engine.rect(group), size, LensInsets(), compose.density)
    }

    /** Center of app [index]'s icon in the open panel of the group at [group]. */
    private fun insideCenter(index: Int, group: Int = GROUP): Offset = panel(group).icons[index].center

    /** Raises the lens over the Travel group and rests there until it opens. */
    private fun holdOpenTheGroup() {
        val target = topCenter(GROUP)
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("lens").performTouchInput {
            down(target - Offset(30f, 30f))
            moveTo(target - Offset(10f, 10f))
            moveTo(target)
        }
        compose.mainClock.advanceTimeBy(1_000)
    }

    /** A point just below the Travel group's open panel. */
    private fun edge() = panel().bounds.let { Offset(it.center.x, it.bottom + 60f) }

    private fun moveAndRest(to: Offset, restMs: Long = 500) {
        compose.onNodeWithTag("lens").performTouchInput {
            val from = currentPosition() ?: to
            moveTo(from + (to - from) / 2f)
            moveTo(to)
        }
        compose.mainClock.advanceTimeBy(restMs)
    }

    private fun lift() {
        compose.onNodeWithTag("lens").performTouchInput { up() }
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
    }

    @Test
    fun holdingOnAGroup_opensItsLens_andLiftingOnAnAppLaunchesIt() {
        setContent()
        holdOpenTheGroup()
        moveAndRest(insideCenter(3))
        lift()
        assertThat(launched).containsExactly("Inside 3")
    }

    @Test
    fun aShortRestOnAGroup_doesntOpenIt_andLiftingThereOpensItForTheNextTouch() {
        setContent()
        val target = topCenter(GROUP)
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("lens").performTouchInput {
            down(target - Offset(30f, 30f))
            moveTo(target)
        }
        compose.mainClock.advanceTimeBy(200)
        lift()
        assertThat(launched).isEmpty()
        compose.onNodeWithTag("lens").performTouchInput { click(insideCenter(4)) }
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        assertThat(launched).containsExactly("Inside 4")
    }

    @Test
    fun draggingOutOfTheGroup_goesBackToTheTopLens() {
        setContent()
        holdOpenTheGroup()
        moveAndRest(insideCenter(1))
        moveAndRest(edge())
        moveAndRest(topCenter(23), restMs = 1_000)
        lift()
        assertThat(launched).containsExactly("App 23")
    }

    @Test
    fun aGroupCanBeLeftAndAnotherOpened_inOneGesture() {
        setContent()
        holdOpenTheGroup()
        moveAndRest(insideCenter(0))
        moveAndRest(edge())
        moveAndRest(topCenter(20), restMs = 1_000)
        moveAndRest(insideCenter(1, group = 20))
        lift()
        assertThat(launched).containsExactly("Pair 1")
    }

    @Test
    fun tappingAGroup_opensIt_andTappingAnAppInsideLaunchesIt() {
        setContent()
        compose.onNodeWithTag("lens").performTouchInput { click(topCenter(GROUP)) }
        compose.waitForIdle()
        assertThat(launched).isEmpty()
        compose.onNodeWithTag("lens").performTouchInput { click(insideCenter(2)) }
        compose.waitForIdle()
        assertThat(launched).containsExactly("Inside 2")
    }

    @Test
    fun tappingOutsideAnOpenGroup_closesIt_andLaunchesNothing() {
        setContent()
        compose.onNodeWithTag("lens").performTouchInput { click(topCenter(GROUP)) }
        compose.waitForIdle()
        compose.onNodeWithTag("lens").performTouchInput { click(edge()) }
        compose.waitForIdle()
        assertThat(launched).isEmpty()
        // Closed, so a tap on an app launches it.
        compose.onNodeWithTag("lens").performTouchInput { click(topCenter(23)) }
        compose.waitForIdle()
        assertThat(launched).containsExactly("App 23")
    }

    @Test
    fun tappingTheBackTarget_closesTheGroup() {
        setContent()
        compose.onNodeWithTag("lens").performTouchInput { click(topCenter(GROUP)) }
        compose.waitForIdle()
        compose.onNodeWithTag("lens").performTouchInput { click(panel().back.center) }
        compose.waitForIdle()
        compose.onNodeWithTag("lens").performTouchInput { click(topCenter(GROUP)) }
        compose.waitForIdle()
        // That tap reopened the group, as it would only if the back target had closed it.
        compose.onNodeWithTag("lens").performTouchInput { click(insideCenter(5)) }
        compose.waitForIdle()
        assertThat(launched).containsExactly("Inside 5")
    }

    @Test
    fun restingOnTheBackTarget_goesBackToTheTopLens() {
        setContent()
        holdOpenTheGroup()
        moveAndRest(insideCenter(0))
        moveAndRest(panel().back.center, restMs = 1_000)
        // The panel covers the lens, so lifting on an app launches it only if the panel has closed.
        moveAndRest(topCenter(23), restMs = 1_000)
        lift()
        assertThat(launched).containsExactly("App 23")
    }

    @Test
    fun holdingOnAnAppInsideAGroup_opensItsMenu() {
        setContent(holdDelayMs = 500)
        holdOpenTheGroup()
        moveAndRest(insideCenter(1), restMs = 1_000)
        compose.onNodeWithText("App info").assertExists()
        val item = compose.onNodeWithText("Hide from home").getBoundsInRoot().let { b ->
            val d = compose.density.density
            Offset((b.left + b.right).value / 2 * d, (b.top + b.bottom).value / 2 * d)
        }
        compose.onNodeWithTag("lens").performTouchInput { moveTo(item) }
        lift()
        assertThat(ran).containsExactly("Hide from home: Inside 1")
        assertThat(launched).isEmpty()
    }

    @Test
    fun restingOnAfterAGroupOpens_opensNoAppMenu_untilTheFingerMoves() {
        setContent(holdDelayMs = 500)
        holdOpenTheGroup()
        compose.mainClock.advanceTimeBy(2_000)
        compose.onNodeWithText("App info").assertDoesNotExist()
        moveAndRest(insideCenter(2), restMs = 1_000)
        compose.onNodeWithText("App info").assertExists()
    }

    @Test
    fun withAScreenReader_aGroupOpensOnClick_andItsAppsLaunch() {
        screenReaderOn()
        setContent()
        compose.onNodeWithContentDescription("Travel").performClick()
        compose.onNodeWithContentDescription("App 0").assertDoesNotExist()
        compose.onNodeWithContentDescription("Inside 2").performClick()
        compose.waitForIdle()
        assertThat(launched).containsExactly("Inside 2")
        compose.onNodeWithContentDescription("App 0").assertExists()
    }

    @Test
    fun aBigGroup_fitsOnScreen_inMoreColumnsAndSmallerCells() {
        val anchor = topCenter(GROUP).let { androidx.compose.ui.geometry.Rect(it, 1f) }
        val panel = groupPanel(GROUP, 60, anchor, size, LensInsets(), compose.density)
        val screen = androidx.compose.ui.geometry.Rect(0f, 0f, size.width.toFloat(), size.height.toFloat())
        assertThat(panel.cells).hasSize(60)
        assertThat(panel.cells.all { screen.contains(it.topLeft) && screen.contains(it.bottomRight - Offset(1f, 1f)) })
            .isTrue()
        // Pixel Launcher's sizes for a small group: four apps in two columns.
        val small = groupPanel(GROUP, 4, anchor, size, LensInsets(), compose.density)
        assertThat(small.cells.map { it.left }.distinct()).hasSize(2)
    }

    @Test
    fun aBigGroup_fillsTheLens_withItsIconsAsLargeAsTheyFit() {
        val anchor = topCenter(GROUP).let { androidx.compose.ui.geometry.Rect(it, 1f) }
        val panel = groupPanel(GROUP, 60, anchor, size, LensInsets(), compose.density)
        val margin = 16 * compose.density.density
        assertThat(panel.bounds.width).isWithin(1f).of(size.width - 2 * margin)
        assertThat(panel.bounds.height).isWithin(1f).of(size.height - 2 * margin)
        // Spread across it: the last row ends at its foot, less its padding.
        assertThat(panel.cells.maxOf { it.bottom }).isWithin(1f).of(panel.bounds.bottom - 12 * compose.density.density)
    }

    @Test
    fun screenshot_bigGroupOpen() {
        val big = (0 until 40).map { app(300 + it, "Big app $it") }
        setContent(
            items = items.mapIndexed { i, item ->
                if (i ==
                    20
                ) {
                    big.first().copy(label = "Big", children = big)
                } else {
                    item
                }
            },
        )
        compose.onNodeWithTag("lens").performTouchInput { click(topCenter(20)) }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/lens_group_big.png", CrossPlatformOptions)
    }

    @Test
    fun screenshot_groupsAtRest() {
        setContent()
        compose.onRoot().captureRoboImage("src/test/screenshots/lens_groups.png", CrossPlatformOptions)
    }

    @Test
    fun screenshot_groupOpen() {
        setContent()
        holdOpenTheGroup()
        moveAndRest(insideCenter(4), restMs = 1_500)
        compose.onRoot().captureRoboImage("src/test/screenshots/lens_group_open.png", CrossPlatformOptions)
    }

    @Test
    fun screenshot_groupTappedOpen() {
        setContent()
        compose.onNodeWithTag("lens").performTouchInput { click(topCenter(GROUP)) }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/lens_group_tapped.png", CrossPlatformOptions)
    }

    /** Turns on touch exploration, as a screen reader such as TalkBack does. */
    private fun screenReaderOn() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        shadowOf(context.getSystemService(AccessibilityManager::class.java)).setTouchExplorationEnabled(true)
    }

    private companion object {
        const val GROUP = 10
    }
}

package nickrout.lenslauncher.lens

import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.settings.IconShape
import nickrout.lenslauncher.data.settings.LensNames
import nickrout.lenslauncher.data.settings.ThemeMode
import nickrout.lenslauncher.fakeApp
import nickrout.lenslauncher.theme.LensTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class LensGridTest {

    @get:Rule val compose = createComposeRule()

    private val items = (0 until 40).map {
        fakeApp(it).let { app ->
            LensItem(
                app.key,
                app.label,
                app.icon,
                isNew =
                    it == 5,
            )
        }
    }
    private val style = LensStyle(
        iconSize = 36.dp,
        scaleFactor = 2.5f,
        showTouchSelection = true,
        hapticOnHover = true,
        backgroundColor = Color(0xFF263238),
    )
    private val launched = mutableListOf<Pair<LensItem, Rect>>()

    private val ran = mutableListOf<String>()

    private val swipes = mutableListOf<String>()

    private fun setContent(style: LensStyle = this.style, holdDelayMs: Int? = null, withSwipes: Boolean = false) {
        compose.setContent {
            LensTheme(ThemeMode.LIGHT, dynamicColor = false) {
                LensGrid(
                    items = items,
                    style = style,
                    onLaunch = { item, rect -> launched += item to rect },
                    modifier = Modifier.size(360.dp, 640.dp).testTag("lens"),
                    holdDelayMs = holdDelayMs,
                    onSwipeUp = if (withSwipes) ({ swipes += "up" }) else null,
                    onSwipeDown = if (withSwipes) ({ swipes += "down" }) else null,
                    loadMenu = { item ->
                        listOf("New message", "App info", "Hide from home").map { label ->
                            LensMenuEntry(label, symbol = R.drawable.ic_info, shortcut = label == "New message") {
                                ran += "$label: ${item.label}"
                            }
                        }
                    },
                )
            }
        }
    }

    /** Raises the lens over [index] and rests there for [restMs], with the frame clock under the test's control. */
    private fun holdOn(index: Int, restMs: Long) {
        val target = restingCenter(index)
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("lens").performTouchInput {
            down(target - Offset(30f, 30f))
            moveTo(target - Offset(10f, 10f))
            moveTo(target)
        }
        compose.mainClock.advanceTimeBy(restMs)
    }

    /**
     * Two fingers down together, the first at [start] and the second beside it, moved [dy] px each in steps, then
     * lifted.
     */
    private fun twoFingerSwipe(dy: Float, secondFingerDelayMs: Long = 0, start: Offset = Offset(300f, 600f)) {
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("lens").performTouchInput {
            down(0, start)
            if (secondFingerDelayMs > 0) advanceEventTime(secondFingerDelayMs)
            down(1, start + Offset(120f, 0f))
            repeat(5) {
                updatePointerBy(0, Offset(0f, dy / 5))
                updatePointerBy(1, Offset(0f, dy / 5))
                move()
            }
            up(0)
            up(1)
        }
        // Long enough for a raised lens to lower and launch.
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
    }

    @Test
    fun twoFingerSwipeUp_opensSearch_andLaunchesNothing() {
        setContent(withSwipes = true)
        twoFingerSwipe(dy = -300f)
        assertThat(swipes).containsExactly("up")
        assertThat(launched).isEmpty()
    }

    @Test
    fun twoFingerSwipeDown_opensNotifications_andLaunchesNothing() {
        setContent(withSwipes = true)
        twoFingerSwipe(dy = 300f)
        assertThat(swipes).containsExactly("down")
        assertThat(launched).isEmpty()
    }

    @Test
    fun twoFingerTap_doesNothing() {
        setContent(withSwipes = true)
        twoFingerSwipe(dy = 0f)
        assertThat(swipes).isEmpty()
        assertThat(launched).isEmpty()
    }

    @Test
    fun lateSecondFinger_isNoSwipe_andTheLensLaunchesAsBefore() {
        setContent(withSwipes = true)
        twoFingerSwipe(dy = -300f, secondFingerDelayMs = 300, start = restingCenter(27) + Offset(0f, 300f))
        assertThat(swipes).isEmpty()
        assertThat(launched.map { it.first.label }).containsExactly("App 27")
    }

    @Test
    fun oneFingerDrag_withSwipesOn_launchesAsBefore() {
        setContent(withSwipes = true)
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("lens").performTouchInput {
            down(restingCenter(27) + Offset(0f, 300f))
            moveTo(restingCenter(27))
            up()
        }
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        assertThat(swipes).isEmpty()
        assertThat(launched.map { it.first.label }).containsExactly("App 27")
    }

    @Test
    fun twoFingers_withSwipesOff_areNoSwipe() {
        setContent(withSwipes = false)
        twoFingerSwipe(dy = -300f, start = restingCenter(27) + Offset(0f, 300f))
        assertThat(swipes).isEmpty()
        assertThat(launched.map { it.first.label }).containsExactly("App 27")
    }

    /** Where [text] is drawn, in px within the lens. */
    private fun centerOf(text: String): Offset {
        val bounds = compose.onNodeWithText(text).getBoundsInRoot()
        val density = compose.density.density
        return Offset(
            (bounds.left + bounds.right).value / 2 * density,
            (bounds.top + bounds.bottom).value / 2 * density,
        )
    }

    @Test
    fun hold_opensTheMenu_andReleasingOnAnItemRunsIt() {
        setContent(holdDelayMs = 500)
        holdOn(22, restMs = 1_000)
        compose.onNodeWithText("App info").assertExists()
        val item = centerOf("Hide from home")
        compose.onNodeWithTag("lens").performTouchInput {
            moveTo(item)
            up()
        }
        compose.mainClock.advanceTimeBy(1_000)
        assertThat(ran).containsExactly("Hide from home: App 22")
        assertThat(launched).isEmpty()
        compose.onNodeWithText("App info").assertDoesNotExist()
    }

    @Test
    fun hold_thenMovingAwayFromTheAppAndMenu_closesIt_andTheLensGoesOn() {
        setContent(holdDelayMs = 500)
        holdOn(22, restMs = 1_000)
        compose.onNodeWithText("App info").assertExists()
        compose.onNodeWithTag("lens").performTouchInput { moveTo(restingCenter(22) + Offset(0f, 300f)) }
        // Shorter than the hold delay, which would open the menu of the app the finger now rests on.
        compose.mainClock.advanceTimeBy(400)
        compose.onNodeWithText("App info").assertDoesNotExist()
        // The lens has caught up with the finger and follows it again, and lifting launches the app beneath it.
        compose.onNodeWithTag("lens").performTouchInput {
            moveTo(restingCenter(27))
            up()
        }
        compose.mainClock.advanceTimeBy(1_000)
        assertThat(ran).isEmpty()
        assertThat(launched.map { it.first.label }).containsExactly("App 27")
    }

    @Test
    fun hold_thenMovingWithinTheMenu_keepsItOpen() {
        setContent(holdDelayMs = 500)
        holdOn(22, restMs = 1_000)
        val item = centerOf("App info")
        compose.onNodeWithTag("lens").performTouchInput { moveTo(item) }
        compose.mainClock.advanceTimeBy(300)
        compose.onNodeWithTag("lens").performTouchInput { moveTo(centerOf("Hide from home")) }
        compose.mainClock.advanceTimeBy(300)
        compose.onNodeWithText("App info").assertExists()
    }

    @Test
    fun hold_thenReleasingOnTheApp_launchesIt() {
        setContent(holdDelayMs = 500)
        holdOn(22, restMs = 1_000)
        compose.onNodeWithText("App info").assertExists()
        compose.onNodeWithTag("lens").performTouchInput { up() }
        compose.mainClock.advanceTimeBy(1_000)
        assertThat(ran).isEmpty()
        assertThat(launched.map { it.first.label }).containsExactly("App 22")
    }

    @Test
    fun shortRest_opensNoMenu() {
        setContent(holdDelayMs = 500)
        holdOn(22, restMs = 300)
        compose.onNodeWithText("App info").assertDoesNotExist()
    }

    @Test
    fun withoutHoldDelay_restingOpensNoMenu() {
        setContent(holdDelayMs = null)
        holdOn(22, restMs = 2_000)
        compose.onNodeWithText("App info").assertDoesNotExist()
        compose.onNodeWithTag("lens").performTouchInput { up() }
        compose.mainClock.advanceTimeBy(1_000)
        assertThat(launched.map { it.first.label }).containsExactly("App 22")
    }

    /** Turns on touch exploration, as a screen reader such as TalkBack does. */
    private fun screenReaderOn() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        shadowOf(context.getSystemService(AccessibilityManager::class.java)).setTouchExplorationEnabled(true)
    }

    @Test
    fun withAScreenReader_longPressingAnApp_opensItsMenu_andAnItemRuns() {
        screenReaderOn()
        setContent(holdDelayMs = 500)
        compose.onNodeWithContentDescription("App 22").performSemanticsAction(SemanticsActions.OnLongClick)
        compose.onNodeWithText("Hide from home").performClick()
        compose.waitForIdle()
        assertThat(ran).containsExactly("Hide from home: App 22")
        assertThat(launched).isEmpty()
        compose.onNodeWithText("App info").assertDoesNotExist()
    }

    @Test
    fun withAScreenReader_andNoHoldMenu_appsHaveNoLongPress() {
        screenReaderOn()
        setContent(holdDelayMs = null)
        compose.onNodeWithContentDescription(
            "App 22",
        ).assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnLongClick))
        compose.onNodeWithContentDescription("App 22").performClick()
        compose.waitForIdle()
        assertThat(launched.map { it.first.label }).containsExactly("App 22")
    }

    @Test
    fun screenshot_lensMenu_hoveredItem() {
        setContent(holdDelayMs = 500)
        holdOn(22, restMs = 1_500)
        // The clock runs freely again, so the move lands and the pill fades fully in.
        compose.mainClock.autoAdvance = true
        compose.onNodeWithTag("lens").performTouchInput { moveTo(centerOf("App info")) }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/lens_menu_hovered.png")
    }

    @Test
    fun screenshot_lensMenu() {
        setContent(holdDelayMs = 500)
        holdOn(22, restMs = 1_500)
        compose.onRoot().captureRoboImage("src/test/screenshots/lens_menu.png")
    }

    /** Center of [index] at rest, in px, from the same engine the composable uses. */
    private fun restingCenter(index: Int): Offset {
        val engine = LensEngine()
        val density = compose.density.density
        val size = androidx.compose.ui.unit.IntSize((360 * density).toInt(), (640 * density).toInt())
        engine.compute(items.size, size, LensInsets(), 36 * density, null, 0f, style)
        return engine.rect(index).center
    }

    /** On the name shown beneath app [index]'s resting icon: its middle, 10dp below the icon and half a line on. */
    private fun onName(index: Int): Offset {
        val engine = LensEngine()
        val density = compose.density.density
        val size = androidx.compose.ui.unit.IntSize((360 * density).toInt(), (640 * density).toInt())
        engine.compute(items.size, size, LensInsets(), 36 * density, null, 0f, style)
        val icon = engine.rect(index)
        return Offset(icon.center.x, icon.bottom + 20 * density)
    }

    @Test
    fun withNamesShown_tappingAName_launchesItsApp() {
        setContent(style.copy(lensNames = LensNames.ALL))
        compose.onNodeWithTag("lens").performTouchInput { click(onName(12)) }
        compose.mainClock.advanceTimeBy(1_000)
        assertThat(launched.map { it.first.label }).containsExactly("App 12")
    }

    @Test
    fun withNamesShown_tappingTheIconBelowAName_stillLaunchesThatIcon() {
        setContent(style.copy(lensNames = LensNames.ALL))
        compose.onNodeWithTag("lens").performTouchInput { click(restingCenter(17)) }
        compose.mainClock.advanceTimeBy(1_000)
        assertThat(launched.map { it.first.label }).containsExactly("App 17")
    }

    @Test
    fun withNamesOff_tappingBelowAnIcon_launchesNothing() {
        setContent()
        compose.onNodeWithTag("lens").performTouchInput { click(onName(12)) }
        compose.mainClock.advanceTimeBy(1_000)
        assertThat(launched).isEmpty()
    }

    @Test
    fun tap_launchesAppUnderFinger() {
        setContent()
        val target = restingCenter(12)
        compose.onNodeWithTag("lens").performTouchInput { click(target) }
        compose.waitForIdle()
        assertThat(launched.map { it.first.label }).containsExactly("App 12")
        assertThat(launched.single().second.contains(target)).isTrue()
    }

    @Test
    fun tapOnGap_launchesNothing() {
        setContent()
        compose.onNodeWithTag("lens").performTouchInput { click(Offset(1f, 1f)) }
        compose.waitForIdle()
        assertThat(launched).isEmpty()
    }

    @Test
    fun dragAndRelease_launchesHoveredAppAfterLensLowers() {
        setContent()
        val start = restingCenter(0)
        val target = restingCenter(27)
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("lens").performTouchInput {
            down(start)
            moveTo(start + Offset(40f, 40f))
            moveTo(target)
        }
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithTag("lens").performTouchInput { up() }
        assertThat(launched).isEmpty()
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
        assertThat(launched.map { it.first.label }).containsExactly("App 27")
    }

    @Test
    fun screenshot_rest() {
        setContent()
        compose.onRoot().captureRoboImage("src/test/screenshots/lens_rest.png")
    }

    @Test
    fun screenshot_lensRaised() = raiseLensAndCapture(style, "lens_raised")

    @Test
    fun screenshot_lensRaised_touchSelectionFollowsShape() =
        raiseLensAndCapture(style.copy(iconShape = IconShape.SUNNY), "lens_raised_sunny")

    @Test
    fun screenshot_lensRaised_withNames() =
        raiseLensAndCapture(style.copy(lensNames = LensNames.ALL), "lens_raised_names")

    private fun raiseLensAndCapture(style: LensStyle, name: String) {
        setContent(style)
        val target = restingCenter(22)
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("lens").performTouchInput {
            down(target - Offset(60f, 60f))
            moveTo(target - Offset(20f, 20f))
            moveTo(target)
        }
        compose.mainClock.advanceTimeBy(1_500) // long enough for the lens strength's bounce to settle
        compose.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    @Test
    fun screenshot_preview() {
        compose.setContent {
            LensPreview(style, Color.Black, "preview", Modifier.fillMaxSize(), homeItemCount = 100)
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/lens_preview.png")
    }

    @Test
    fun screenshot_preview_usesIconShape() {
        compose.setContent {
            LensPreview(
                style.copy(iconShape = IconShape.FOUR_SIDED_COOKIE),
                Color.Black,
                "preview",
                Modifier.fillMaxSize(),
                homeItemCount = 100,
            )
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/lens_preview_four_sided_cookie.png")
    }
}

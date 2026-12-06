package nickrout.lenslauncher.lens

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import nickrout.lenslauncher.data.settings.IconShape
import nickrout.lenslauncher.fakeApp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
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

    private fun setContent(style: LensStyle = this.style) {
        compose.setContent {
            LensGrid(
                items = items,
                style = style,
                onLaunch = { item, rect -> launched += item to rect },
                modifier = Modifier.size(360.dp, 640.dp).testTag("lens"),
            )
        }
    }

    /** Center of [index] at rest, in px, from the same engine the composable uses. */
    private fun restingCenter(index: Int): Offset {
        val engine = LensEngine()
        val density = compose.density.density
        val size = androidx.compose.ui.unit.IntSize((360 * density).toInt(), (640 * density).toInt())
        engine.compute(items.size, size, LensInsets(), 36 * density, null, 0f, style)
        return engine.rect(index).center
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
            LensPreview(style, Color.Black, "preview", Modifier.fillMaxSize())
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
            )
        }
        compose.onRoot().captureRoboImage("src/test/screenshots/lens_preview_four_sided_cookie.png")
    }
}

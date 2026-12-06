package nickrout.lenslauncher.data.apps

import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.collect.Range
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import nickrout.lenslauncher.data.settings.IconShape
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class IconRendererTest {

    private val size = 100

    @Test
    fun everyShape_fillsTheIconSquare() {
        val icon = AdaptiveIconDrawable(ColorDrawable(Color.RED), null)
        IconShape.entries.forEach { shape ->
            val bitmap = IconRenderer.renderShaped(icon, size, shape)
            val filled = (0 until size).flatMap { x -> (0 until size).map { y -> x to y } }
                .filter { (x, y) -> Color.alpha(bitmap.getPixel(x, y)) > 0 }
            assertWithMessage("$shape center").that(bitmap.getPixel(50, 50)).isEqualTo(Color.RED)
            assertWithMessage("$shape width").that(filled.maxOf { it.first } - filled.minOf { it.first })
                .isAtLeast(size - 4)
            assertWithMessage("$shape height").that(filled.maxOf { it.second } - filled.minOf { it.second })
                .isAtLeast(size - 4)
        }
    }

    @Test
    fun everyShape_staysInsideTheIconSquare() {
        // Launcher3's seven-sided cookie overhangs the top of its viewport, which flattened it when masked.
        IconShape.entries.forEach { shape ->
            val points = IconRenderer.shapePath(shape, size.toFloat()).approximate(0.05f)
            for (i in points.indices step 3) {
                assertWithMessage("$shape x").that(points[i + 1]).isIn(Range.closed(-0.01f, size + 0.01f))
                assertWithMessage("$shape y").that(points[i + 2]).isIn(Range.closed(-0.01f, size + 0.01f))
            }
        }
    }

    @Test
    fun adaptiveIcon_isMaskedToShape() {
        val icon = AdaptiveIconDrawable(ColorDrawable(Color.RED), ColorDrawable(Color.TRANSPARENT))

        val circle = IconRenderer.renderShaped(icon, size, IconShape.CIRCLE)
        val square = IconRenderer.renderShaped(icon, size, IconShape.SQUARE)

        assertThat(circle.getPixel(50, 50)).isEqualTo(Color.RED)
        assertThat(Color.alpha(circle.getPixel(1, 1))).isEqualTo(0)
        // The rounded square covers more of the corner than the circle does.
        assertThat(square.getPixel(12, 12)).isEqualTo(Color.RED)
        assertThat(Color.alpha(circle.getPixel(12, 12))).isEqualTo(0)
    }

    @Test
    fun adaptiveIcon_layersBleedBeyondTheMask() {
        // The foreground is drawn at 150% of the icon size, so a centered foreground fills the visible shape.
        val icon = AdaptiveIconDrawable(ColorDrawable(Color.BLUE), ColorDrawable(Color.GREEN))
        val bitmap = IconRenderer.renderShaped(icon, size, IconShape.SQUARE)
        assertThat(bitmap.getPixel(10, 50)).isEqualTo(Color.GREEN)
    }

    @Test
    fun legacyIcon_isShrunkOntoWhiteShape() {
        val bitmap = IconRenderer.renderShaped(ColorDrawable(Color.RED), size, IconShape.CIRCLE)
        assertThat(bitmap.getPixel(50, 50)).isEqualTo(Color.RED)
        assertThat(bitmap.getPixel(50, 8)).isEqualTo(Color.WHITE)
        assertThat(Color.alpha(bitmap.getPixel(1, 1))).isEqualTo(0)
    }

    @Test
    fun shadow_isAFaintHaloThatFallsDownward() {
        val icon = AdaptiveIconDrawable(ColorDrawable(Color.RED), null)
        val bitmap = IconRenderer.renderShaped(icon, size, IconShape.CIRCLE, shadow = true)

        assertThat(bitmap.getPixel(50, 50)).isEqualTo(Color.RED)
        // The circle is inset by the blur radius (4px of 100), leaving the edge pixels to the shadow.
        val above = bitmap.getPixel(50, 1)
        val below = bitmap.getPixel(50, size - 2)
        assertThat(Color.alpha(above)).isGreaterThan(0)
        assertThat(Color.alpha(below)).isGreaterThan(Color.alpha(above))
        // Black and faint: well under the half opacity color sorting counts as visible.
        assertThat(Color.red(below)).isEqualTo(0)
        assertThat(Color.alpha(below)).isLessThan(64)
    }

    @Test
    fun shadow_leavesTheIconColorUnchanged() {
        val icon = AdaptiveIconDrawable(ColorDrawable(Color.BLUE), null)
        val flat = IconRenderer.renderShaped(icon, size, IconShape.SQUARE)
        val shadowed = IconRenderer.renderShaped(icon, size, IconShape.SQUARE, shadow = true)
        assertThat(IconRenderer.dominantColor(shadowed)).isEqualTo(IconRenderer.dominantColor(flat))
    }
}

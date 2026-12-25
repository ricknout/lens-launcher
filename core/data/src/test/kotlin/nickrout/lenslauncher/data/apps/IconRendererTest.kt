package nickrout.lenslauncher.data.apps

import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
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

    @Test
    fun packIcon_keepsThePacksOwnShapeWithAShadow() {
        // A legacy pack icon: a red square inset within transparent space, as packs draw their own shapes.
        val icon = InsetDrawable(ColorDrawable(Color.RED), 0.25f)
        val bitmap = IconRenderer.renderPackIcon(icon, size, IconShape.CIRCLE)

        assertThat(bitmap.getPixel(50, 50)).isEqualTo(Color.RED)
        // The square's corner is kept, where a circle mask would have cut it, and nothing white is added behind.
        assertThat(bitmap.getPixel(28, 28)).isEqualTo(Color.RED)
        assertThat(Color.alpha(bitmap.getPixel(15, 50))).isLessThan(40)
        // Its shadow follows the square's outline just outside it.
        assertThat(Color.alpha(bitmap.getPixel(50, 75))).isGreaterThan(0)
    }

    @Test
    fun adaptivePackIcon_isMaskedToShape() {
        val icon = AdaptiveIconDrawable(ColorDrawable(Color.RED), null)
        val bitmap = IconRenderer.renderPackIcon(icon, size, IconShape.CIRCLE)
        assertThat(bitmap.getPixel(50, 50)).isEqualTo(Color.RED)
        assertThat(Color.alpha(bitmap.getPixel(8, 8))).isLessThan(40)
    }

    @Test
    fun packFallback_drawsTheAppScaledOnTheBackAndCutByTheMask() {
        val app = AdaptiveIconDrawable(ColorDrawable(Color.RED), null)
        val back = ColorDrawable(Color.BLUE)
        // The mask cuts away the left half of the app's icon.
        val mask = ClipDrawable(ColorDrawable(Color.BLACK), Gravity.START, ClipDrawable.HORIZONTAL).apply {
            level = 5000
        }
        val bitmap = IconRenderer.renderPackFallback(app, back, mask, null, 0.5f, size, IconShape.SQUARE)

        assertThat(bitmap.getPixel(60, 50)).isEqualTo(Color.RED)
        assertThat(bitmap.getPixel(40, 50)).isEqualTo(Color.BLUE)
        // Outside the half-size app icon, the back shows.
        assertThat(bitmap.getPixel(10, 50)).isEqualTo(Color.BLUE)
    }

    private val tones = IconTones(fill = Color.rgb(0x40, 0x48, 0x4C), symbol = Color.rgb(0xC1, 0xE8, 0xFF))

    /** A square of [color], [fraction] of the drawable's size, in its middle. */
    private fun square(color: Int, fraction: Float) = InsetDrawable(ColorDrawable(color), (1 - fraction) / 2)

    private fun assertSymbolAt(bitmap: android.graphics.Bitmap, x: Int, y: Int) =
        assertWithMessage("symbol at $x,$y").that(bitmap.getPixel(x, y)).isEqualTo(tones.symbol)

    private fun assertFillAt(bitmap: android.graphics.Bitmap, x: Int, y: Int) =
        assertWithMessage("fill at $x,$y").that(bitmap.getPixel(x, y)).isEqualTo(tones.fill)

    @Test
    fun monochrome_drawsTheIconsOwnMonochromeLayer() {
        // A full-bleed red foreground would generate a solid symbol, so a symbol only in the middle is the layer.
        val icon = AdaptiveIconDrawable(ColorDrawable(Color.WHITE), ColorDrawable(Color.RED), square(Color.BLACK, 0.2f))
        val bitmap = IconRenderer.renderMonochrome(icon, size, IconShape.SQUARE, tones)
        assertSymbolAt(bitmap, 50, 50)
        assertFillAt(bitmap, 30, 50)
    }

    @Test
    fun monochrome_withoutALayer_generatesTheSymbol_fromALightSymbolOnAColor() {
        val icon = AdaptiveIconDrawable(ColorDrawable(Color.BLUE), square(Color.WHITE, 0.3f))
        val bitmap = IconRenderer.renderMonochrome(icon, size, IconShape.SQUARE, tones)
        assertSymbolAt(bitmap, 50, 50)
        assertFillAt(bitmap, 15, 50)
    }

    @Test
    fun monochrome_withoutALayer_generatesTheSymbol_fromADarkSymbolOnWhite() {
        val icon = AdaptiveIconDrawable(ColorDrawable(Color.WHITE), square(Color.DKGRAY, 0.3f))
        val bitmap = IconRenderer.renderMonochrome(icon, size, IconShape.SQUARE, tones)
        assertSymbolAt(bitmap, 50, 50)
        assertFillAt(bitmap, 15, 50)
    }

    @Test
    fun monochrome_aGeneratedSymbol_isFittedToHalfTheIcon() {
        // A tiny symbol is drawn at the size a designed monochrome layer's would be.
        val icon = AdaptiveIconDrawable(ColorDrawable(Color.BLUE), square(Color.WHITE, 0.1f))
        val bitmap = IconRenderer.renderMonochrome(icon, size, IconShape.SQUARE, tones)
        val row = (0 until size).filter { bitmap.getPixel(it, 50) == tones.symbol }
        assertThat(row.last() - row.first() + 1).isIn(Range.closed(42, 50))
    }

    @Test
    fun monochrome_aLegacyIcon_readsItsBackgroundFromInsideItsOutline() {
        // A legacy icon: a pale square with a colored mark, transparent around it.
        val icon = LayerDrawable(arrayOf(square(Color.LTGRAY, 0.8f), square(Color.RED, 0.2f)))
        val bitmap = IconRenderer.renderMonochrome(icon, size, IconShape.SQUARE, tones)
        // Only the mark is the symbol, fitted to half the icon; the pale square around it is not.
        assertSymbolAt(bitmap, 50, 50)
        assertFillAt(bitmap, 15, 50)
    }

    @Test
    fun monochrome_aLegacyIconOfOneColor_becomesItsOutline() {
        val icon = square(Color.RED, 0.5f)
        val bitmap = IconRenderer.renderMonochrome(icon, size, IconShape.SQUARE, tones)
        assertSymbolAt(bitmap, 50, 50)
        assertSymbolAt(bitmap, 30, 50)
        assertFillAt(bitmap, 15, 50)
    }

    @Test
    fun iconTones_comeFromTheSystemPalette_orTheDefaultBlue() {
        val names = mapOf(
            android.R.color.system_neutral2_700 to 1,
            android.R.color.system_accent1_100 to 2,
            android.R.color.system_accent1_700 to 3,
        )
        val read = { id: Int -> names.getValue(id) }
        assertThat(IconTones.of(dark = true, read)).isEqualTo(IconTones(fill = 1, symbol = 2))
        assertThat(IconTones.of(dark = false, read)).isEqualTo(IconTones(fill = 2, symbol = 3))
        assertThat(IconTones.of(dark = true, null)).isEqualTo(IconTones.FALLBACK_DARK)
        assertThat(IconTones.of(dark = false, null)).isEqualTo(IconTones.FALLBACK_LIGHT)
    }
}

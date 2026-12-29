package nickrout.lenslauncher.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GoogleAppTest {

    /** A layer that draws a solid rectangle at [left], [top], [width] and [height], each a share of its bounds. */
    private class Layer(val left: Float, val top: Float, val width: Float, val height: Float) : Drawable() {
        private val paint = Paint().apply { color = Color.WHITE }

        override fun draw(canvas: Canvas) {
            val b = bounds
            canvas.drawRect(
                RectF(
                    b.left + b.width() * left,
                    b.top + b.height() * top,
                    b.left + b.width() * (left + width),
                    b.top + b.height() * (top + height),
                ),
                paint,
            )
        }

        override fun setAlpha(alpha: Int) = Unit

        override fun setColorFilter(colorFilter: ColorFilter?) = Unit

        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** The drawn part of [bitmap] as left, top, right and bottom. */
    private fun drawn(bitmap: Bitmap): List<Int> {
        var l = bitmap.width
        var t = bitmap.height
        var r = -1
        var b = -1
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                if (Color.alpha(bitmap.getPixel(x, y)) > 128) {
                    l = minOf(l, x)
                    t = minOf(t, y)
                    r = maxOf(r, x)
                    b = maxOf(b, y)
                }
            }
        }
        return listOf(l, t, r + 1, b + 1)
    }

    /** However large and wherever a layer draws its G, it fills a symbol's glyph area, centered. */
    @Test
    fun fitGlyph_fitsWhateverTheLayerDraws_intoTheGlyphArea() {
        val size = 72
        val glyph = (size * GoogleApp.GLYPH_SHARE).toInt()
        for (layer in listOf(Layer(0.33f, 0.33f, 0.33f, 0.33f), Layer(0f, 0f, 1f, 1f), Layer(0.1f, 0.5f, 0.3f, 0.3f))) {
            val bitmap = GoogleApp.fitGlyph(layer, size)!!
            val (l, t, r, b) = drawn(bitmap)
            assertThat(r - l).isIn(glyph - 2..glyph + 1)
            assertThat(b - t).isIn(glyph - 2..glyph + 1)
            assertThat(l).isIn((size - glyph) / 2 - 1..(size - glyph) / 2 + 1)
            assertThat(t).isIn((size - glyph) / 2 - 1..(size - glyph) / 2 + 1)
        }
    }

    /** A wide G keeps its proportions: as wide as the glyph area, and centered top to bottom. */
    @Test
    fun fitGlyph_keepsProportions() {
        val size = 72
        val glyph = (size * GoogleApp.GLYPH_SHARE).toInt()
        val (l, t, r, b) = drawn(GoogleApp.fitGlyph(Layer(0.2f, 0.4f, 0.6f, 0.3f), size)!!)
        assertThat(r - l).isIn(glyph - 2..glyph + 1)
        assertThat(b - t).isIn(glyph / 2 - 2..glyph / 2 + 1)
        assertThat((t + b) / 2).isIn(size / 2 - 1..size / 2 + 1)
    }

    @Test
    fun fitGlyph_ofAnEmptyLayer_isNull() {
        assertThat(GoogleApp.fitGlyph(Layer(0f, 0f, 0f, 0f), 72)).isNull()
    }
}

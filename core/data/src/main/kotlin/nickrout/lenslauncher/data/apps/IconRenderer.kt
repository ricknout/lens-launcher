package nickrout.lenslauncher.data.apps

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Path
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import androidx.annotation.ColorInt
import androidx.core.graphics.PathParser
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import java.util.EnumMap
import nickrout.lenslauncher.data.settings.IconShape

object IconRenderer {

    /**
     * Adaptive icon layers are 108 units with the visible 72-unit mask centred, so each layer extends a quarter
     * of the icon size beyond every edge.
     */
    private const val ADAPTIVE_LAYER_INSET = 0.25f

    /** Launcher3 shrinks legacy (non-adaptive) icons to 70% and places them on a white shape. */
    private const val LEGACY_ICON_SCALE = 0.7f

    private const val COLOR_SAMPLE_PX = 48

    private val basePaths = EnumMap<IconShape, Path>(IconShape::class.java)

    /** The outline of [shape], scaled to a square of [sizePx]. */
    fun shapePath(shape: IconShape, sizePx: Float): Path {
        val base = synchronized(basePaths) {
            basePaths.getOrPut(shape) { PathParser.createPathFromPathData(shape.pathData) }
        }
        val scale = sizePx / IconShape.VIEWPORT
        return Path(base).apply { transform(Matrix().apply { setScale(scale, scale) }) }
    }

    /** Renders [drawable] into a square ARGB bitmap of [sizePx], as is. */
    fun render(drawable: Drawable, sizePx: Int): Bitmap {
        val bitmap = createBitmap(sizePx, sizePx)
        drawable.drawInto(Canvas(bitmap), 0, 0, sizePx, sizePx)
        return bitmap
    }

    /**
     * Renders an app icon masked to [shape], as Pixel Launcher does: adaptive icons draw both layers full-bleed
     * inside the shape, and legacy icons are scaled down onto a white shape.
     */
    fun renderShaped(drawable: Drawable, sizePx: Int, shape: IconShape): Bitmap {
        val bitmap = createBitmap(sizePx, sizePx)
        val canvas = Canvas(bitmap)
        canvas.clipPath(shapePath(shape, sizePx.toFloat()))
        if (drawable is AdaptiveIconDrawable) {
            val inset = (sizePx * ADAPTIVE_LAYER_INSET).toInt()
            listOfNotNull(drawable.background, drawable.foreground).forEach {
                it.drawInto(canvas, -inset, -inset, sizePx + inset, sizePx + inset)
            }
        } else {
            canvas.drawColor(Color.WHITE)
            val inset = (sizePx * (1 - LEGACY_ICON_SCALE) / 2).toInt()
            drawable.drawInto(canvas, inset, inset, sizePx - inset, sizePx - inset)
        }
        return bitmap
    }

    private fun Drawable.drawInto(canvas: Canvas, left: Int, top: Int, right: Int, bottom: Int) {
        val oldBounds = copyBounds()
        setBounds(left, top, right, bottom)
        draw(canvas)
        bounds = oldBounds
    }

    /** The colour [bitmap] reads as, used for colour sorting; see [IconColor]. */
    @ColorInt
    fun dominantColor(bitmap: Bitmap): Int {
        // A small sample is plenty to judge colour and keeps loading hundreds of icons cheap.
        val sample = if (bitmap.width > COLOR_SAMPLE_PX) bitmap.scale(COLOR_SAMPLE_PX, COLOR_SAMPLE_PX) else bitmap
        val pixels = IntArray(sample.width * sample.height)
        sample.getPixels(pixels, 0, sample.width, 0, 0, sample.width, sample.height)
        if (sample !== bitmap) sample.recycle()
        return IconColor.of(pixels)
    }
}

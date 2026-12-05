package nickrout.lenslauncher.data.apps

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.Drawable
import androidx.annotation.ColorInt
import androidx.core.graphics.createBitmap
import androidx.palette.graphics.Palette

object IconRenderer {

    /** Renders [drawable] into a square ARGB bitmap of [sizePx]. */
    fun render(drawable: Drawable, sizePx: Int): Bitmap {
        val bitmap = createBitmap(sizePx, sizePx)
        val canvas = android.graphics.Canvas(bitmap)
        val oldBounds = drawable.copyBounds()
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        drawable.bounds = oldBounds
        return bitmap
    }

    /** The most populous palette swatch, used for colour sorting. */
    @ColorInt
    fun dominantColor(bitmap: Bitmap): Int {
        val swatches = runCatching { Palette.from(bitmap).generate().swatches }.getOrDefault(emptyList())
        return swatches.maxByOrNull { it.population }?.rgb ?: Color.BLACK
    }
}

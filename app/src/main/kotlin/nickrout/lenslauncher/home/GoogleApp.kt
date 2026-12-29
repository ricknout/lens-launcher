package nickrout.lenslauncher.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.core.graphics.createBitmap
import nickrout.lenslauncher.data.apps.AppEntry
import nickrout.lenslauncher.data.apps.AppKey

/**
 * The Google app, which home's Google button and two-finger swipe right open. Its home is the Discover feed: Pixel
 * Launcher shows that feed as a page beside its home screen, but Google offers no way for other launchers to, so Lens
 * Launcher opens the app instead.
 */
object GoogleApp {
    const val PACKAGE = "com.google.android.googlequicksearchbox"

    /** The Google app's own entry among [apps], or null if it isn't installed. A work profile's copy doesn't count. */
    fun keyIn(apps: Collection<AppEntry>): AppKey? =
        apps.firstOrNull { it.app.key.packageName == PACKAGE && !it.app.isWorkProfile }?.app?.key

    /**
     * The Google app's G, from its icon's monochrome layer (Android 13+), [sizePx] square and opaque where the G is,
     * for tinting as a symbol. Lens Launcher doesn't bundle Google's logo, so this is the installed app's own. Null
     * where the icon has no such layer.
     */
    fun glyph(context: Context, sizePx: Int): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        val icon = try {
            context.packageManager.getApplicationIcon(PACKAGE)
        } catch (_: Exception) {
            return null
        }
        val monochrome = (icon as? AdaptiveIconDrawable)?.monochrome ?: return null
        return fitGlyph(monochrome, sizePx)
    }

    /**
     * Draws [layer] large, finds where it's drawn, and fits that, kept in proportion, centered in a [sizePx] square
     * within a symbol's glyph area ([GLYPH_SHARE] of it), so the G sits in the button as a symbol does. It goes by
     * what's drawn rather than where an adaptive icon's layer is meant to put it, since Google app versions differ.
     * Null if nothing is drawn.
     */
    fun fitGlyph(layer: Drawable, sizePx: Int): Bitmap? {
        val renderPx = sizePx * RENDER_SCALE
        val large = createBitmap(renderPx, renderPx)
        layer.setBounds(0, 0, renderPx, renderPx)
        layer.draw(Canvas(large))
        val bounds = drawnBounds(large) ?: return null
        val glyphPx = sizePx * GLYPH_SHARE
        val scale = glyphPx / maxOf(bounds.width(), bounds.height())
        val width = bounds.width() * scale
        val height = bounds.height() * scale
        val left = (sizePx - width) / 2f
        val top = (sizePx - height) / 2f
        val bitmap = createBitmap(sizePx, sizePx)
        Canvas(bitmap).drawBitmap(
            large,
            bounds,
            RectF(left, top, left + width, top + height),
            Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG),
        )
        large.recycle()
        return bitmap
    }

    /** The smallest rectangle holding every pixel of [bitmap] that isn't nearly transparent, or null if none is. */
    private fun drawnBounds(bitmap: Bitmap): Rect? {
        val width = bitmap.width
        val pixels = IntArray(width * bitmap.height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, bitmap.height)
        var left = width
        var top = bitmap.height
        var right = -1
        var bottom = -1
        for (i in pixels.indices) {
            if (Color.alpha(pixels[i]) <= MIN_ALPHA) continue
            val x = i % width
            val y = i / width
            if (x < left) left = x
            if (x > right) right = x
            if (y < top) top = y
            if (y > bottom) bottom = y
        }
        return if (right < 0) null else Rect(left, top, right + 1, bottom + 1)
    }

    /** How much larger than the button's symbol the layer is drawn, to find the G and keep it sharp when fitted. */
    private const val RENDER_SCALE = 4

    /** How much of a symbol's box its glyph takes: Material Symbols draw within 20 of their 24 units. */
    const val GLYPH_SHARE = 20f / 24f

    /** Below this alpha, a pixel counts as undrawn: an antialiased edge's faintest trace. */
    private const val MIN_ALPHA = 24
}

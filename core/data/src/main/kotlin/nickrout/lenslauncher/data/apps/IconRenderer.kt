package nickrout.lenslauncher.data.apps

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import androidx.annotation.ColorInt
import androidx.core.graphics.PathParser
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.core.graphics.withTranslation
import java.util.EnumMap
import kotlin.math.ceil
import nickrout.lenslauncher.data.settings.IconShape

object IconRenderer {

    /**
     * Adaptive icon layers are 108 units with the visible 72-unit mask centered, so each layer extends a quarter
     * of the icon size beyond every edge.
     */
    private const val ADAPTIVE_LAYER_INSET = 0.25f

    /** Launcher3 shrinks legacy (non-adaptive) icons to 70% and places them on a white shape. */
    private const val LEGACY_ICON_SCALE = 0.7f

    private const val COLOR_SAMPLE_PX = 48

    // Launcher3's icon shadow (ShadowGenerator), as fractions of the icon bitmap's size and alphas out of 255.
    private const val SHADOW_BLUR = 1.68f / 48
    private const val KEY_SHADOW_DISTANCE = 1f / 48
    private const val AMBIENT_SHADOW_ALPHA = 25
    private const val KEY_SHADOW_ALPHA = 7

    private val basePaths = EnumMap<IconShape, Path>(IconShape::class.java)

    /** The outline of [shape], scaled to a square of [sizePx]. */
    fun shapePath(shape: IconShape, sizePx: Float): Path {
        val base = synchronized(basePaths) {
            basePaths.getOrPut(shape) { fitToViewport(PathParser.createPathFromPathData(shape.pathData)) }
        }
        val scale = sizePx / IconShape.VIEWPORT
        return Path(base).apply { transform(Matrix().apply { setScale(scale, scale) }) }
    }

    /**
     * Keeps [path]'s outline inside the viewport. Some Launcher3 paths spill past it (the seven-sided cookie
     * spans about -1.3 to 97.4 vertically), which flattens the overhanging edge when an icon is masked into a
     * bitmap of the viewport's size. Those are centered, and shrunk only if too big to fit; paths already inside
     * keep Launcher3's size and margins.
     */
    private fun fitToViewport(path: Path): Path {
        // computeBounds includes Bézier control points, so measure the flattened outline instead.
        val points = path.approximate(0.05f)
        val bounds = RectF(Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE)
        for (i in points.indices step 3) bounds.union(points[i + 1], points[i + 2])
        val viewport = IconShape.VIEWPORT
        if (bounds.left >= 0f && bounds.top >= 0f && bounds.right <= viewport && bounds.bottom <= viewport) return path
        val scale = minOf(1f, viewport / maxOf(bounds.width(), bounds.height()))
        return Path(path).apply {
            transform(
                Matrix().apply {
                    setTranslate(-bounds.centerX(), -bounds.centerY())
                    postScale(scale, scale)
                    postTranslate(viewport / 2, viewport / 2)
                },
            )
        }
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
     *
     * With [shadow], the shape is inset to leave room for Pixel Launcher's soft shadow beneath it: an ambient
     * shadow all round and a fainter key shadow offset downward, both blurred from the shape's outline.
     */
    fun renderShaped(drawable: Drawable, sizePx: Int, shape: IconShape, shadow: Boolean = false): Bitmap {
        if (!shadow) return renderShapedFlat(drawable, sizePx, shape)
        val blur = sizePx * SHADOW_BLUR
        val inset = shadowInset(sizePx)
        val contentPx = sizePx - 2 * inset
        val bitmap = createBitmap(sizePx, sizePx)
        val canvas = Canvas(bitmap)
        val outline = shapePath(shape, contentPx.toFloat()).apply { offset(inset.toFloat(), inset.toFloat()) }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL) }
        paint.alpha = AMBIENT_SHADOW_ALPHA
        canvas.drawPath(outline, paint)
        paint.alpha = KEY_SHADOW_ALPHA
        canvas.withTranslation(y = sizePx * KEY_SHADOW_DISTANCE) { drawPath(outline, paint) }
        val content = renderShapedFlat(drawable, contentPx, shape)
        canvas.drawBitmap(content, inset.toFloat(), inset.toFloat(), null)
        content.recycle()
        return bitmap
    }

    /** How far a shadowed icon of [sizePx] insets its shape on each side, to leave room for the shadow. */
    fun shadowInset(sizePx: Int): Int = ceil(sizePx * SHADOW_BLUR).toInt()

    private fun renderShapedFlat(drawable: Drawable, sizePx: Int, shape: IconShape): Bitmap {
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

    /** The color [bitmap] reads as, used for color sorting; see [IconColor]. */
    @ColorInt
    fun dominantColor(bitmap: Bitmap): Int {
        // A small sample is plenty to judge color and keeps loading hundreds of icons cheap.
        val sample = if (bitmap.width > COLOR_SAMPLE_PX) bitmap.scale(COLOR_SAMPLE_PX, COLOR_SAMPLE_PX) else bitmap
        val pixels = IntArray(sample.width * sample.height)
        sample.getPixels(pixels, 0, sample.width, 0, 0, sample.width, sample.height)
        if (sample !== bitmap) sample.recycle()
        return IconColor.of(pixels)
    }
}

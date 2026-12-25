package nickrout.lenslauncher.data.apps

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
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

    private val topRightPoints = EnumMap<IconShape, PointF>(IconShape::class.java)

    /**
     * Where [shape]'s outline meets a line from its center toward its top-right corner, as a fraction of its size: where
     * Pixel Launcher centers a notification dot.
     */
    fun topRightPoint(shape: IconShape): PointF = synchronized(topRightPoints) {
        topRightPoints.getOrPut(shape) {
            val points = shapePath(shape, 1f).approximate(0.001f)
            // The outline's point closest to the diagonal, among those up and to the right of the center.
            var best = PointF(1f, 0f)
            var bestOff = Float.MAX_VALUE
            for (i in points.indices step 3) {
                val x = points[i + 1] - 0.5f
                val y = 0.5f - points[i + 2]
                if (x <= 0f || y <= 0f) continue
                val off = kotlin.math.abs(x - y)
                if (off < bestOff) {
                    bestOff = off
                    best = PointF(points[i + 1], points[i + 2])
                }
            }
            best
        }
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

    /**
     * Renders an icon pack's icon with the shadow app icons have. An adaptive one is masked to [shape] like any app
     * icon; any other keeps the shape the pack drew, and its shadow follows that outline.
     */
    fun renderPackIcon(drawable: Drawable, sizePx: Int, shape: IconShape): Bitmap {
        if (drawable is AdaptiveIconDrawable) return renderShaped(drawable, sizePx, shape, shadow = true)
        val contentPx = sizePx - 2 * shadowInset(sizePx)
        val content = createBitmap(contentPx, contentPx)
        drawable.drawInto(Canvas(content), 0, 0, contentPx, contentPx)
        return withShadow(content, sizePx)
    }

    /**
     * Renders an app an icon pack doesn't cover the way the pack asks: [back], then the app's own icon (in [shape])
     * at [scale] of the size with [mask]'s opaque parts cut away, then [front] on top.
     */
    fun renderPackFallback(
        appIcon: Drawable,
        back: Drawable,
        mask: Drawable?,
        front: Drawable?,
        scale: Float,
        sizePx: Int,
        shape: IconShape,
    ): Bitmap {
        val contentPx = sizePx - 2 * shadowInset(sizePx)
        val content = createBitmap(contentPx, contentPx)
        val canvas = Canvas(content)
        back.drawInto(canvas, 0, 0, contentPx, contentPx)
        val iconPx = (contentPx * scale).toInt().coerceAtLeast(1)
        val icon = renderShapedFlat(appIcon, iconPx, shape)
        val layer = createBitmap(contentPx, contentPx)
        val layerCanvas = Canvas(layer)
        val offset = (contentPx - iconPx) / 2f
        layerCanvas.drawBitmap(icon, offset, offset, Paint(Paint.FILTER_BITMAP_FLAG))
        icon.recycle()
        if (mask != null) {
            val maskBitmap = createBitmap(contentPx, contentPx)
            mask.drawInto(Canvas(maskBitmap), 0, 0, contentPx, contentPx)
            val cut = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }
            layerCanvas.drawBitmap(maskBitmap, 0f, 0f, cut)
            maskBitmap.recycle()
        }
        canvas.drawBitmap(layer, 0f, 0f, null)
        layer.recycle()
        front?.drawInto(canvas, 0, 0, contentPx, contentPx)
        return withShadow(content, sizePx)
    }

    /**
     * Renders a square [image] (a custom icon) full-bleed in [shape], with the shadow app icons have, so a photo
     * fills the icon as an adaptive icon's layers do.
     */
    fun renderImage(image: Bitmap, sizePx: Int, shape: IconShape): Bitmap {
        val contentPx = sizePx - 2 * shadowInset(sizePx)
        val content = createBitmap(contentPx, contentPx)
        val canvas = Canvas(content)
        canvas.clipPath(shapePath(shape, contentPx.toFloat()))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(image, null, Rect(0, 0, contentPx, contentPx), paint)
        return withShadow(content, sizePx)
    }

    /**
     * Renders a group's icon as Pixel Launcher draws a folder: [shape] filled with [fill], holding up to the first
     * four of [previews] (the group's app icons) in a 2×2 grid, with the shadow app icons have.
     */
    fun renderFolder(previews: List<Bitmap>, sizePx: Int, shape: IconShape, @ColorInt fill: Int): Bitmap {
        val contentPx = sizePx - 2 * shadowInset(sizePx)
        val content = createBitmap(contentPx, contentPx)
        val canvas = Canvas(content)
        canvas.drawPath(shapePath(shape, contentPx.toFloat()), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill })
        val cell = contentPx * FOLDER_PREVIEW_SCALE
        val gap = contentPx * FOLDER_PREVIEW_GAP
        val start = (contentPx - 2 * cell - gap) / 2
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        previews.take(FOLDER_PREVIEWS).forEachIndexed { i, preview ->
            val left = start + (i % 2) * (cell + gap)
            val top = start + (i / 2) * (cell + gap)
            canvas.drawBitmap(preview, null, RectF(left, top, left + cell, top + cell), paint)
        }
        return withShadow(content, sizePx)
    }

    /** How many app icons a folder icon previews, and each one's size and the gap between them, of the folder's. */
    private const val FOLDER_PREVIEWS = 4
    private const val FOLDER_PREVIEW_SCALE = 0.34f
    private const val FOLDER_PREVIEW_GAP = 0.04f

    /** Places [content] inset in a bitmap of [sizePx] over the icon shadow cast from its own alpha. */
    private fun withShadow(content: Bitmap, sizePx: Int): Bitmap {
        val inset = shadowInset(sizePx).toFloat()
        val bitmap = createBitmap(sizePx, sizePx)
        val canvas = Canvas(bitmap)
        val blur = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            maskFilter = BlurMaskFilter(sizePx * SHADOW_BLUR, BlurMaskFilter.Blur.NORMAL)
        }
        val offset = IntArray(2)
        val shadow = content.extractAlpha(blur, offset)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        paint.alpha = AMBIENT_SHADOW_ALPHA
        canvas.drawBitmap(shadow, inset + offset[0], inset + offset[1], paint)
        paint.alpha = KEY_SHADOW_ALPHA
        canvas.drawBitmap(shadow, inset + offset[0], inset + offset[1] + sizePx * KEY_SHADOW_DISTANCE, paint)
        shadow.recycle()
        canvas.drawBitmap(content, inset, inset, null)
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

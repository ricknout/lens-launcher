package nickrout.lenslauncher.data.iconpack

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import nickrout.lenslauncher.data.apps.AppSorter
import nickrout.lenslauncher.data.apps.IconRenderer
import java.util.Locale
import kotlin.math.abs

data class IconPackInfo(val packageName: String, val label: String)

/** A loaded icon pack that can theme app icons. */
class IconPack(
    val info: IconPackInfo,
    private val resources: Resources,
    private val filter: AppFilter,
) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private val backImages by lazy { filter.backImages.mapNotNull { drawable(it, null) } }
    private val maskImage by lazy { filter.maskImage?.let { drawable(it, null) } }
    private val frontImage by lazy { filter.frontImage?.let { drawable(it, null) } }

    /**
     * The pack's icon for [component], or [fallback] composited onto the pack's back, mask and front
     * images, or [fallback] itself when the pack has no back images.
     */
    fun iconFor(component: ComponentName, fallback: Bitmap, sizePx: Int): Bitmap {
        val key = component.toString()
        filter.components[key]?.let { name -> drawable(name, sizePx)?.let { return it } }
        val implicitName = component.flattenToString().lowercase(Locale.ROOT).replace('.', '_').replace('/', '_')
        drawable(implicitName, sizePx)?.let { return it }
        return compose(fallback, sizePx)
    }

    private fun compose(icon: Bitmap, sizePx: Int): Bitmap {
        if (backImages.isEmpty()) return icon
        val back = closestBackImage(icon)
        val result = createBitmap(sizePx, sizePx)
        val canvas = Canvas(result)
        val full = RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat())
        canvas.drawBitmap(back, null, full, paint)
        val scaled = sizePx * filter.scale
        val dst = RectF((sizePx - scaled) / 2f, (sizePx - scaled) / 2f, (sizePx + scaled) / 2f, (sizePx + scaled) / 2f)
        val mask = maskImage
        if (mask != null) {
            val layer = createBitmap(sizePx, sizePx)
            val layerCanvas = Canvas(layer)
            layerCanvas.drawBitmap(icon, null, dst, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            layerCanvas.drawBitmap(mask, null, full, paint)
            paint.xfermode = null
            canvas.drawBitmap(layer, 0f, 0f, paint)
            layer.recycle()
        } else {
            canvas.drawBitmap(icon, null, dst, paint)
        }
        frontImage?.let { canvas.drawBitmap(it, null, full, paint) }
        return result
    }

    private fun closestBackImage(icon: Bitmap): Bitmap {
        if (backImages.size == 1) return backImages.first()
        val iconHue = AppSorter.hue(IconRenderer.dominantColor(icon))
        return backImages.minBy { abs(AppSorter.hue(IconRenderer.dominantColor(it)) - iconHue) }
    }

    @SuppressLint("DiscouragedApi") // Icon packs are only addressable by resource name.
    private fun drawable(name: String, sizePx: Int?): Bitmap? {
        val id = resources.getIdentifier(name, "drawable", info.packageName)
        if (id == 0) return null
        val drawable = runCatching { ResourcesCompat.getDrawable(resources, id, null) }.getOrNull() ?: return null
        val size = sizePx ?: drawable.intrinsicWidth.takeIf { it > 0 } ?: return null
        return IconRenderer.render(drawable, size)
    }
}

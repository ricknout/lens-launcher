package nickrout.lenslauncher.lens

import kotlin.math.min
import kotlin.math.sqrt

/**
 * Lays out [Grid] items under the lens. Reuses one buffer between frames so drawing allocates nothing.
 *
 * After [compute], item `i` occupies `rects[4i] (left), rects[4i+1] (top), rects[4i+2] (right), rects[4i+3] (bottom)`.
 */
class LensLayout {

    var rects: FloatArray = FloatArray(0)
        private set

    var itemCount: Int = 0
        private set

    /**
     * @param viewWidth full width of the drawing surface, used as the lens boundary
     * @param viewHeight full height of the drawing surface, used as the lens boundary
     * @param touchX lens center, or a negative value when there is no lens
     * @param touchY lens center, or a negative value when there is no lens
     * @param multiplier lens strength from 0 (no lens) to 1 (fully shown)
     * @return index of the item under the touch point, or -1 when there is none
     */
    fun compute(
        grid: Grid,
        viewWidth: Float,
        viewHeight: Float,
        insetLeft: Float,
        insetTop: Float,
        touchX: Float,
        touchY: Float,
        multiplier: Float,
        config: LensConfig,
    ): Int {
        val count = grid.itemCount
        if (rects.size < count * 4) rects = FloatArray(count * 4)
        itemCount = count
        val hasLens = touchX >= 0 && touchY >= 0
        var selected = -1
        var index = 0
        for (row in 0 until grid.rows) {
            for (column in 0 until grid.columns) {
                if (index >= count) break
                var left = insetLeft + (column + 1) * grid.spacingHorizontal + column * grid.itemSize
                var top = insetTop + (row + 1) * grid.spacingVertical + row * grid.itemSize
                var right = left + grid.itemSize
                var bottom = top + grid.itemSize
                if (hasLens && config.type == LensType.BUBBLE) {
                    val centerX = (left + right) / 2f
                    val centerY = (top + bottom) / 2f
                    val size = polarLayout(centerX, centerY, right - left, touchX, touchY, multiplier, config)
                    if (!size.isNaN()) {
                        left = point[0] - size / 2f
                        top = point[1] - size / 2f
                        right = point[0] + size / 2f
                        bottom = point[1] + size / 2f
                    }
                    if (touchX in left..right && touchY in top..bottom) selected = index
                } else if (hasLens) {
                    val centerX = (left + right) / 2f
                    val centerY = (top + bottom) / 2f
                    val width = right - left
                    val height = bottom - top
                    val shiftedX = LensCalculator.shiftPoint(
                        touchX,
                        centerX,
                        viewWidth,
                        multiplier,
                        config.distortionFactor,
                    )
                    val shiftedY = LensCalculator.shiftPoint(
                        touchY,
                        centerY,
                        viewHeight,
                        multiplier,
                        config.distortionFactor,
                    )
                    val scaledX = LensCalculator.scalePoint(
                        touchX,
                        centerX,
                        width,
                        viewWidth,
                        multiplier,
                        config.distortionFactor,
                        config.scaleFactor,
                    )
                    val scaledY = LensCalculator.scalePoint(
                        touchY,
                        centerY,
                        height,
                        viewHeight,
                        multiplier,
                        config.distortionFactor,
                        config.scaleFactor,
                    )
                    val size = when {
                        config.distortionFactor > 0f && config.scaleFactor > 0f ->
                            LensCalculator.squareScaledSize(scaledX, shiftedX, scaledY, shiftedY)

                        config.distortionFactor > 0f && config.scaleFactor == 0f -> width

                        else -> Float.NaN
                    }
                    if (!size.isNaN()) {
                        left = shiftedX - size / 2f
                        top = shiftedY - size / 2f
                        right = shiftedX + size / 2f
                        bottom = shiftedY + size / 2f
                    }
                    if (touchX in left..right && touchY in top..bottom) selected = index
                }
                val offset = index * 4
                rects[offset] = left
                rects[offset + 1] = top
                rects[offset + 2] = right
                rects[offset + 3] = bottom
                index++
            }
        }
        return selected
    }

    private val point = FloatArray(2)

    /**
     * Lays out one item of the bubble lens: leaves its new center in [point] and returns its size, or NaN to leave it
     * as it is. The size is the bubble's own enlargement ([LensCalculator.polarMagnification]) at its least anywhere
     * across the item at rest, so a large item fits where the bubble squeezes most under it, and none shrinks further
     * than the bubble squeezes. The paper's way, moving the item's far corner as
     * [LensCalculator.scalePoint] does, mixes the bubble's outward squeeze and sideways stretch for items at angles
     * between the axes and shrank them to nothing near the rim. An item is sized this way while any of it is within
     * the bubble, even with its center outside: sized only by its center, an item just inside the rim, reaching into the
     * squeeze within, jumped back to its own size as its center crossed. Items wholly outside keep their own size, and
     * the scale factor fades to none at the rim, so sizes change smoothly as items cross it.
     */
    private fun polarLayout(
        centerX: Float,
        centerY: Float,
        width: Float,
        touchX: Float,
        touchY: Float,
        multiplier: Float,
        config: LensConfig,
    ): Float {
        val radius = config.bubbleRadiusPx
        val magnification = 1f + (config.bubbleMagnification - 1f) * multiplier
        LensCalculator.polarShift(touchX, touchY, centerX, centerY, radius, magnification, point)
        if (radius <= 0f || magnification <= 1f) return Float.NaN
        val dx = centerX - touchX
        val dy = centerY - touchY
        val distance = sqrt(dx * dx + dy * dy)
        if (config.scaleFactor == 0f) return width
        val fade = if (distance < radius) (1f - distance / radius).let { it * it } else 0f
        val scale = LensConfig.MIN_SCALE_FACTOR +
            (config.scaleFactor - LensConfig.MIN_SCALE_FACTOR) * multiplier * fade
        // The enlargement falls from the focus to its least two thirds of the way out, then rises to 1 at the rim, so
        // across the item it's least at one of its ends or at that point.
        val reach = scale * width * HALF_DIAGONAL
        if (distance - reach >= radius) return width
        val near = (distance - reach).coerceAtLeast(0f)
        val far = distance + reach
        val deepest = radius * DEEPEST_SQUEEZE
        var least = min(
            LensCalculator.polarMagnification(near, radius, magnification),
            LensCalculator.polarMagnification(far, radius, magnification),
        )
        if (deepest in near..far) least = min(least, LensCalculator.polarMagnification(deepest, radius, magnification))
        return width * scale * least
    }

    /** Index of the item containing ([x], [y]) after the last [compute], or -1. Last match wins, as when drawing. */
    fun hitTest(x: Float, y: Float): Int {
        var hit = -1
        for (i in 0 until itemCount) {
            val o = i * 4
            if (x >= rects[o] && x <= rects[o + 2] && y >= rects[o + 1] && y <= rects[o + 3]) hit = i
        }
        return hit
    }

    private companion object {
        /** Half a square's diagonal over its side: how far a square reaches from its center at most. */
        const val HALF_DIAGONAL = 0.7071068f

        /** Where, as a share of the radius, the bubble squeezes most. */
        const val DEEPEST_SQUEEZE = 2f / 3f
    }
}

package nickrout.lenslauncher.lens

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
                if (hasLens) {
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

    /** Index of the item containing ([x], [y]) after the last [compute], or -1. Last match wins, as when drawing. */
    fun hitTest(x: Float, y: Float): Int {
        var hit = -1
        for (i in 0 until itemCount) {
            val o = i * 4
            if (x >= rects[o] && x <= rects[o + 2] && y >= rects[o + 1] && y <= rects[o + 3]) hit = i
        }
        return hit
    }
}

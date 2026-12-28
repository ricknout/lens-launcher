package nickrout.lenslauncher.lens

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Equispaced grid and Graphical Fisheye Lens math, after Sarkar & Brown, "Graphical Fisheye Views" (1993).
 */
object LensCalculator {

    /**
     * The item count nearest [target] that fills a [width] × [height] grid exactly, with no partly empty last row.
     * [calculateGrid] fills rows from the top, so most counts leave the last row short; this searches outward
     * from [target], alternating below and above, for a count whose grid is a full rectangle. Returns [target] if
     * none is found within half of it either way.
     */
    fun fullGridCount(width: Int, height: Int, target: Int): Int {
        if (width <= 0 || height <= 0 || target <= 1) return target
        fun isFull(count: Int) = calculateGrid(width, height, count, 0f).let { it.columns * it.rows == count }
        for (offset in 0..target / 2) {
            if (isFull(target - offset)) return target - offset
            if (isFull(target + offset)) return target + offset
        }
        return target
    }

    fun calculateGrid(width: Int, height: Int, itemCount: Int, itemSize: Float): Grid {
        val columns: Int
        val rows: Int
        if (itemCount <= 1) {
            columns = itemCount
            rows = itemCount
        } else {
            val squareSize = optimalSquareSize(width, height, itemCount)
            columns = ceil(width / squareSize).toInt()
            rows = ceil(itemCount.toDouble() / columns.toDouble()).toInt()
        }
        return Grid(
            itemCount = itemCount,
            columns = columns,
            rows = rows,
            itemSize = itemSize,
            spacingHorizontal = (width.toFloat() - columns * itemSize) / (columns + 1),
            spacingVertical = (height.toFloat() - rows * itemSize) / (rows + 1),
        )
    }

    /** Largest side length for [itemCount] squares packed into a [width] x [height] rectangle. */
    fun optimalSquareSize(width: Int, height: Int, itemCount: Int): Double {
        // Source: https://math.stackexchange.com/questions/466198
        val x = width.toDouble()
        val y = height.toDouble()
        val n = itemCount.toDouble()
        val px = ceil(sqrt(n * x / y))
        val sx = if (floor(px * y / x) * px < n) y / ceil(px * y / x) else x / px
        val py = ceil(sqrt(n * y / x))
        val sy = if (floor(py * x / y) * py < n) x / ceil(x * py / y) else y / py
        return max(sx, sy)
    }

    /** Moves [itemPosition] away from [lensPosition] along one axis. */
    fun shiftPoint(
        lensPosition: Float,
        itemPosition: Float,
        boundary: Float,
        multiplier: Float,
        distortionFactor: Float,
    ): Float {
        if (lensPosition < 0) return itemPosition
        val a = abs(lensPosition - itemPosition)
        val b = max(lensPosition, boundary - lensPosition)
        val x = a / b
        val d = multiplier * distortionFactor
        val y = ((1.0f + d) * x) / (1.0f + (d * x))
        val newDistanceFromCenter = b * y
        return if (lensPosition >= itemPosition) {
            lensPosition - newDistanceFromCenter
        } else {
            lensPosition + newDistanceFromCenter
        }
    }

    /** Shifts the edge of an item, which is then used to derive its magnified size. */
    fun scalePoint(
        lensPosition: Float,
        itemPosition: Float,
        itemSize: Float,
        boundary: Float,
        multiplier: Float,
        distortionFactor: Float,
        scaleFactor: Float,
    ): Float {
        if (lensPosition < 0) return itemSize
        val d = LensConfig.MIN_SCALE_FACTOR + (scaleFactor - LensConfig.MIN_SCALE_FACTOR) * multiplier
        val edge = if (lensPosition >= itemPosition) {
            itemPosition - d * (itemSize / 2.0f)
        } else {
            itemPosition + d * (itemSize / 2.0f)
        }
        return shiftPoint(lensPosition, edge, boundary, multiplier, distortionFactor)
    }

    /**
     * Moves the point ([x], [y]) away from the focus ([focusX], [focusY]) by the polar transformation (Sarkar & Brown,
     * equation 11), writing the result into [out]'s first two values. Its distance r from the focus becomes
     * r_max · G(r / r_max), with G the function [shiftPoint] applies to each axis, and its direction is kept.
     *
     * The paper takes r_max to the screen's edge along each ray, but that turns sharply where rays pass a corner, and an
     * item and its corner either side of the turn change size in jumps. Instead r_max follows an ellipse through the
     * reach [shiftPoint] uses on each axis, the distance to the farther edge, so it changes smoothly with direction and
     * along the axes matches the full-screen lens. Like [shiftPoint], it can move points past the near edges.
     */
    fun polarShift(
        focusX: Float,
        focusY: Float,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        distortionFactor: Float,
        out: FloatArray,
    ) {
        out[0] = x
        out[1] = y
        val vx = x - focusX
        val vy = y - focusY
        val r = sqrt(vx * vx + vy * vy)
        if (r == 0f || distortionFactor <= 0f) return
        val reachX = max(focusX, width - focusX)
        val reachY = max(focusY, height - focusY)
        if (reachX <= 0f || reachY <= 0f) return
        val cos = vx / r / reachX
        val sin = vy / r / reachY
        val rMax = 1f / sqrt(cos * cos + sin * sin)
        val n = r / rMax
        val shifted = rMax * ((1f + distortionFactor) * n) / (1f + distortionFactor * n)
        val k = shifted / r
        out[0] = focusX + vx * k
        out[1] = focusY + vy * k
    }

    /**
     * The distortion that shows [progress] of a lens with [distortionFactor], measured by how far it moves icons.
     *
     * [shiftPoint] maps an item's relative distance x to (1 + d)x / (1 + dx), an effect that saturates in d: with a
     * distortion of 2.5, half the distortion already moves icons two thirds of the way. The furthest any item moves
     * is (√(1 + d) − 1) / (√(1 + d) + 1) of the boundary, so this inverts that, returning the d whose furthest
     * shift is [progress] times the full lens's. Animating progress then moves icons in proportion, so a spring on
     * it looks like a spring. Progress may overshoot 1 a little; 0 and 1 give 0 and [distortionFactor].
     */
    fun distortionForProgress(progress: Float, distortionFactor: Float): Float {
        if (progress <= 0f || distortionFactor <= 0f) return 0f
        val full = sqrt(1.0 + distortionFactor)
        val shift = (progress * (full - 1) / (full + 1)).coerceAtMost(MAX_SHIFT)
        val root = (1 + shift) / (1 - shift)
        return (root * root - 1).toFloat()
    }

    /** Below 1, where the distortion for a shift becomes infinite; far beyond any real overshoot. */
    private const val MAX_SHIFT = 0.99

    fun squareScaledSize(
        scaledPositionX: Float,
        shiftedPositionX: Float,
        scaledPositionY: Float,
        shiftedPositionY: Float,
    ): Float = 2.0f * min(abs(scaledPositionX - shiftedPositionX), abs(scaledPositionY - shiftedPositionY))
}

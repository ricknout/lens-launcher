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
     * Moves the point ([x], [y]) away from the focus ([focusX], [focusY]) within a bubble of [radius], writing the
     * result into [out]'s first two values. Its direction from the focus is kept, and its distance r becomes
     * radius · h(r / radius), where h(t) = mt + (2 − 2m)t² + (m − 1)t³ for the [magnification] m: h spreads the middle
     * of the bubble m times apart, and at the rim h(1) = 1 and h′(1) = 1, so the bubble meets the still grid around it
     * with no ring of squeezed icons. h stays increasing for m below 4. Points at or past the rim don't move.
     *
     * This bounds the polar transformation of Sarkar & Brown (equation 11), whose reach to the screen's edge bent
     * every row on screen and squeezed icons far from the finger. Each point moves (m − 1) · radius · t(1 − t)² from
     * where it rests, in proportion to m − 1, so growing m from 1 grows the bubble evenly.
     */
    fun polarShift(
        focusX: Float,
        focusY: Float,
        x: Float,
        y: Float,
        radius: Float,
        magnification: Float,
        out: FloatArray,
    ) {
        out[0] = x
        out[1] = y
        val vx = x - focusX
        val vy = y - focusY
        val r = sqrt(vx * vx + vy * vy)
        if (r == 0f || r >= radius || magnification == 1f) return
        val t = r / radius
        val h = magnification * t + (2f - 2f * magnification) * t * t + (magnification - 1f) * t * t * t
        val k = radius * h / r
        out[0] = focusX + vx * k
        out[1] = focusY + vy * k
    }

    /**
     * How much [polarShift] enlarges a small square at [distance] from the focus, for a bubble of [radius] and
     * [magnification]: the lesser of its stretch outward, h′(t), and around, h(t) / t, since a square must fit both.
     * It's [magnification] at the focus and 1 at and past the rim, and never below m − 4(m − 1) / 3, at two thirds of
     * the way out.
     */
    fun polarMagnification(distance: Float, radius: Float, magnification: Float): Float {
        if (distance >= radius) return 1f
        val t = distance / radius
        val m = magnification
        val outward = m - 4f * (m - 1f) * t + 3f * (m - 1f) * t * t
        if (t == 0f) return m
        val around = m + (2f - 2f * m) * t + (m - 1f) * t * t
        return min(outward, around)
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

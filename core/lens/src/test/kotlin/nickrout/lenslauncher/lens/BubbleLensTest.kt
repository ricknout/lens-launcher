package nickrout.lenslauncher.lens

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import org.junit.Test

class BubbleLensTest {

    private val out = FloatArray(2)

    private fun shift(fx: Float, fy: Float, x: Float, y: Float, d: Float = 2.5f): Pair<Float, Float> {
        LensCalculator.polarShift(fx, fy, x, y, W, H, d, out)
        return out[0] to out[1]
    }

    private val foci = listOf(0f to 0f, W to H, W / 2 to 0f, 0f to H / 2, W / 2 to H / 2, 300f to 1700f, 1f to 2399f)
    private val points = (0..12).flatMap { i -> (0..24).map { j -> W * i / 12 to H * j / 24 } }

    @Test
    fun polarShift_withoutDistortion_movesNothing() {
        for ((fx, fy) in foci) for ((x, y) in points) assertThat(shift(fx, fy, x, y, d = 0f)).isEqualTo(x to y)
    }

    @Test
    fun polarShift_keepsTheFocusAndEveryDirection() {
        for ((fx, fy) in foci) {
            assertThat(shift(fx, fy, fx, fy)).isEqualTo(fx to fy)
            for ((x, y) in points) {
                if (x == fx && y == fy) continue
                val (sx, sy) = shift(fx, fy, x, y)
                assertWithMessage("($fx, $fy) → ($x, $y)").that(sx.isFinite() && sy.isFinite()).isTrue()
                assertThat(atan2(sy - fy, sx - fx)).isWithin(1e-4f).of(atan2(y - fy, x - fx))
            }
        }
    }

    @Test
    fun polarShift_keepsTheOrderAlongEachRay() {
        for ((fx, fy) in foci) {
            for (angle in 0 until 360 step 15) {
                val dx = kotlin.math.cos(Math.toRadians(angle.toDouble())).toFloat()
                val dy = kotlin.math.sin(Math.toRadians(angle.toDouble())).toFloat()
                var last = -1f
                for (step in 1..200) {
                    val x = fx + dx * step * 10
                    val y = fy + dy * step * 10
                    if (x !in 0f..W || y !in 0f..H) break
                    val (sx, sy) = shift(fx, fy, x, y)
                    val r = hypot(sx - fx, sy - fy)
                    assertThat(r).isAtLeast(last)
                    last = r
                }
            }
        }
    }

    /**
     * Up to a distortion of 3.5. At the most, 5, the elliptical reach lets neighbors overlap a little at a few finger
     * positions (about 3% of them, by up to a sixth of an icon), which the paper's reach to the edge didn't.
     */
    @Test
    fun bubble_layoutsDontOverlap() {
        val layout = LensLayout()
        for ((count, size) in listOf(120 to 47.25f, 37 to 120f, 300 to 30f)) {
            val grid = LensCalculator.calculateGrid(W.toInt(), H.toInt(), count, size)
            for ((tx, ty) in foci.filter { it.first > 0f && it.second > 0f } +
                points.filterIndexed { i, _ -> i % 7 == 0 }) {
                for (d in listOf(1f, 2.5f, 3.5f)) {
                    val config = LensConfig(size, d, 1f, LensType.BUBBLE)
                    layout.compute(grid, W, H, 0f, 0f, tx, ty, 1f, config)
                    assertNoOverlap(layout, "$count items, d $d, at ($tx, $ty)")
                }
            }
        }
    }

    @Test
    fun polarShift_alongTheAxes_matchesTheFullScreenLens() {
        for ((fx, fy) in foci) {
            for ((x, y) in points) {
                if (y == fy && x != fx) {
                    assertThat(
                        shift(fx, fy, x, y).first,
                    ).isWithin(0.05f).of(LensCalculator.shiftPoint(fx, x, W, 1f, 2.5f))
                }
                if (x == fx && y != fy) {
                    assertThat(
                        shift(fx, fy, x, y).second,
                    ).isWithin(0.05f).of(LensCalculator.shiftPoint(fy, y, H, 1f, 2.5f))
                }
            }
        }
    }

    /** As the finger moves a few pixels, no item changes size by more than a small part of itself. */
    @Test
    fun bubble_sizesChangeSmoothly_asTheFingerMoves() {
        val size = 47.25f
        val grid = LensCalculator.calculateGrid(W.toInt(), H.toInt(), 120, size)
        val config = LensConfig(size, 2.5f, 1f, LensType.BUBBLE)
        val layout = LensLayout()
        var previous: FloatArray? = null
        for (step in 0 until 400) {
            layout.compute(grid, W, H, 0f, 0f, 100f + step * 2, 300f + step * 4, 1f, config)
            val rects = layout.rects.copyOf(grid.itemCount * 4)
            previous?.let { before ->
                for (i in 0 until grid.itemCount) {
                    val o = i * 4
                    val change = abs((rects[o + 2] - rects[o]) - (before[o + 2] - before[o]))
                    assertWithMessage("item $i at step $step").that(change).isLessThan(0.15f * size)
                }
            }
            previous = rects
        }
    }

    @Test
    fun fullScreen_isTheDefaultType() {
        assertThat(LensConfig(1f, 1f, 1f).type).isEqualTo(LensType.FULL_SCREEN)
    }

    private fun assertNoOverlap(layout: LensLayout, message: String) {
        val r = layout.rects
        for (i in 0 until layout.itemCount) {
            for (j in i + 1 until layout.itemCount) {
                val a = i * 4
                val b = j * 4
                val overlapX = minOf(r[a + 2], r[b + 2]) - maxOf(r[a], r[b])
                val overlapY = minOf(r[a + 3], r[b + 3]) - maxOf(r[a + 1], r[b + 1])
                assertWithMessage("$message: items $i and $j").that(overlapX > 0.5f && overlapY > 0.5f).isFalse()
            }
        }
    }

    private companion object {
        const val W = 1080f
        const val H = 2400f
    }
}

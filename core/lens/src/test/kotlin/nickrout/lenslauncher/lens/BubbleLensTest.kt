package nickrout.lenslauncher.lens

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import org.junit.Test

class BubbleLensTest {

    private val out = FloatArray(2)

    private fun shift(fx: Float, fy: Float, x: Float, y: Float, m: Float = M, radius: Float = R): Pair<Float, Float> {
        LensCalculator.polarShift(fx, fy, x, y, radius, m, out)
        return out[0] to out[1]
    }

    private val foci = listOf(0f to 0f, W to H, W / 2 to 0f, 0f to H / 2, W / 2 to H / 2, 300f to 1700f, 1f to 2399f)
    private val points = (0..12).flatMap { i -> (0..24).map { j -> W * i / 12 to H * j / 24 } }

    @Test
    fun polarShift_withoutMagnification_movesNothing() {
        for ((fx, fy) in foci) for ((x, y) in points) assertThat(shift(fx, fy, x, y, m = 1f)).isEqualTo(x to y)
    }

    @Test
    fun polarShift_keepsTheFocusAndEveryDirection_andMovesPointsOutward() {
        for ((fx, fy) in foci) {
            assertThat(shift(fx, fy, fx, fy)).isEqualTo(fx to fy)
            for ((x, y) in points) {
                if (x == fx && y == fy) continue
                val (sx, sy) = shift(fx, fy, x, y)
                assertThat(atan2(sy - fy, sx - fx)).isWithin(1e-4f).of(atan2(y - fy, x - fx))
                assertThat(hypot(sx - fx, sy - fy)).isAtLeast(hypot(x - fx, y - fy) - 1e-3f)
            }
        }
    }

    @Test
    fun polarShift_leavesEverythingOutsideTheBubbleStill_andStaysInsideIt() {
        for ((fx, fy) in foci) {
            for ((x, y) in points) {
                val r = hypot(x - fx, y - fy)
                val (sx, sy) = shift(fx, fy, x, y)
                if (r >= R) {
                    assertThat(sx to sy).isEqualTo(x to y)
                } else {
                    assertThat(hypot(sx - fx, sy - fy)).isAtMost(R + 1e-2f)
                }
            }
        }
    }

    @Test
    fun polarShift_keepsTheOrderAlongEachRay_upToTheMostMagnification() {
        for (m in listOf(1.5f, 2.5f, 3f)) {
            for (angle in 0 until 360 step 15) {
                val dx = cos(Math.toRadians(angle.toDouble())).toFloat()
                val dy = sin(Math.toRadians(angle.toDouble())).toFloat()
                var last = -1f
                for (step in 1..200) {
                    val r = step * R / 180f
                    val (sx, sy) = shift(W / 2, H / 2, W / 2 + dx * r, H / 2 + dy * r, m)
                    val shifted = hypot(sx - W / 2, sy - H / 2)
                    assertThat(shifted).isAtLeast(last)
                    last = shifted
                }
            }
        }
    }

    /** Points just inside the rim barely move, so the bubble meets the grid around it without a seam. */
    @Test
    fun polarShift_meetsTheStillGridSmoothlyAtTheRim() {
        val (sx, _) = shift(0f, 0f, R - 1f, 0f)
        assertThat(sx).isWithin(0.01f).of(R - 1f)
    }

    /** Points move in proportion to the magnification beyond 1, so growing it from 1 grows the bubble evenly. */
    @Test
    fun polarShift_movesPointsInProportionToTheMagnification() {
        val rest = 300f
        val full = shift(0f, 0f, rest, 0f, m = 3f).first - rest
        val half = shift(0f, 0f, rest, 0f, m = 2f).first - rest
        assertThat(half).isWithin(1e-3f).of(full / 2)
    }

    /** As the finger moves a few pixels, no item changes size by more than a small part of itself. */
    @Test
    fun bubble_sizesChangeSmoothly_asTheFingerMoves() {
        val size = 47.25f
        val grid = LensCalculator.calculateGrid(W.toInt(), H.toInt(), 120, size)
        for (scale in listOf(1f, 2f, 3.5f)) {
            val config = LensConfig(size, 2.5f, scale, LensType.BUBBLE, R, M)
            val layout = LensLayout()
            var previous: FloatArray? = null
            for (step in 0 until 400) {
                layout.compute(grid, W, H, 0f, 0f, 100f + step * 2, 300f + step * 4, 1f, config)
                val rects = layout.rects.copyOf(grid.itemCount * 4)
                previous?.let { before ->
                    for (i in 0 until grid.itemCount) {
                        val o = i * 4
                        val change = abs((rects[o + 2] - rects[o]) - (before[o + 2] - before[o]))
                        assertWithMessage("scale $scale, item $i at step $step").that(change)
                            .isLessThan(0.2f * size)
                    }
                }
                previous = rects
            }
        }
    }

    /**
     * As the finger moves a pixel, no item changes size by more than about two pixels: not even one crossing the bubble's
     * rim, which shrinks as it enters and grows back as it leaves, with no jump.
     */
    @Test
    fun bubble_itemsCrossTheRimWithoutAJump() {
        val layout = LensLayout()
        for ((count, size) in listOf(120 to 47.25f, 37 to 120f)) {
            val grid = LensCalculator.calculateGrid(W.toInt(), H.toInt(), count, size)
            for (radius in listOf(262.5f, R)) {
                for (m in listOf(2.5f, 3f)) {
                    for (scale in listOf(1f, 2f)) {
                        val config = LensConfig(size, 2.5f, scale, LensType.BUBBLE, radius, m)
                        var previous: FloatArray? = null
                        var largest = 0f
                        for (step in 0 until 600) {
                            layout.compute(grid, W, H, 0f, 0f, 240f + step, 900f + step / 2f, 1f, config)
                            val rects = layout.rects.copyOf(grid.itemCount * 4)
                            previous?.let { before ->
                                for (i in 0 until grid.itemCount) {
                                    val o = i * 4
                                    val change = abs((rects[o + 2] - rects[o]) - (before[o + 2] - before[o]))
                                    largest = maxOf(largest, change)
                                }
                            }
                            previous = rects
                        }
                        assertWithMessage("$count items of $size, radius $radius, magnification $m, scale $scale")
                            .that(largest).isLessThan(2.5f)
                    }
                }
            }
        }
    }

    @Test
    fun bubble_layoutsDontOverlap() {
        val layout = LensLayout()
        for ((count, size) in listOf(120 to 47.25f, 37 to 120f, 300 to 30f)) {
            val grid = LensCalculator.calculateGrid(W.toInt(), H.toInt(), count, size)
            val touches = foci.filter { it.first > 0f && it.second > 0f } + points.filterIndexed { i, _ -> i % 7 == 0 }
            for ((tx, ty) in touches) {
                for (radius in listOf(260f, R, 1050f)) {
                    for (m in listOf(1.5f, 2.5f, 3f)) {
                        val config = LensConfig(size, 2.5f, 1f, LensType.BUBBLE, radius, m)
                        layout.compute(grid, W, H, 0f, 0f, tx, ty, 1f, config)
                        assertNoOverlap(layout, "$count items, radius $radius, magnification $m, at ($tx, $ty)")
                    }
                }
            }
        }
    }

    /**
     * Items wholly outside the bubble don't change. Those reaching into it from outside shrink to fit its squeeze, but
     * stay where they are.
     */
    @Test
    fun bubble_leavesItemsOutsideItAlone() {
        val grid = LensCalculator.calculateGrid(W.toInt(), H.toInt(), 120, 47.25f)
        val rest = LensLayout().apply { compute(grid, W, H, 0f, 0f, -1f, -1f, 0f, LensConfig(47.25f, 2.5f, 2f)) }
        val layout = LensLayout()
        val (tx, ty) = W / 2 to H / 2
        layout.compute(grid, W, H, 0f, 0f, tx, ty, 1f, LensConfig(47.25f, 2.5f, 2f, LensType.BUBBLE, R, M))
        var moved = 0
        for (i in 0 until grid.itemCount) {
            val o = i * 4
            val cx = (rest.rects[o] + rest.rects[o + 2]) / 2
            val cy = (rest.rects[o + 1] + rest.rects[o + 3]) / 2
            val same = (0..3).all { rest.rects[o + it] == layout.rects[o + it] }
            val distance = hypot(cx - tx, cy - ty)
            if (distance >= R + 47.25f * 0.7071068f) {
                assertThat(same).isTrue()
            } else if (distance >= R) {
                assertThat((layout.rects[o] + layout.rects[o + 2]) / 2).isWithin(1e-3f).of(cx)
                assertThat((layout.rects[o + 1] + layout.rects[o + 3]) / 2).isWithin(1e-3f).of(cy)
            } else if (!same) {
                moved++
            }
        }
        assertThat(moved).isGreaterThan(0)
    }

    /** Icons shrink no further than the bubble squeezes: a third of their size at 3, half at 2.5. */
    @Test
    fun bubble_iconsNeverShrinkBelowTheBubblesSqueeze() {
        val size = 47.25f
        val grid = LensCalculator.calculateGrid(W.toInt(), H.toInt(), 120, size)
        val layout = LensLayout()
        for ((m, least) in listOf(2.5f to 0.5f, 3f to 1f / 3f)) {
            val config = LensConfig(size, 2.5f, 1f, LensType.BUBBLE, R, m)
            for ((tx, ty) in points.filterIndexed { i, _ -> i % 5 == 0 }) {
                layout.compute(grid, W, H, 0f, 0f, tx, ty, 1f, config)
                for (i in 0 until grid.itemCount) {
                    val o = i * 4
                    assertThat(layout.rects[o + 2] - layout.rects[o]).isAtLeast(size * least - 0.01f)
                }
            }
        }
    }

    @Test
    fun polarMagnification_isTheMagnificationAtTheFocus_andOneFromTheRim() {
        assertThat(LensCalculator.polarMagnification(0f, R, M)).isEqualTo(M)
        assertThat(LensCalculator.polarMagnification(R, R, M)).isEqualTo(1f)
        assertThat(LensCalculator.polarMagnification(R - 0.01f, R, M)).isWithin(1e-3f).of(1f)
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

        /** 300dp at 2.625 pixels per dp, the default. */
        const val R = 787.5f
        const val M = 2.5f
    }
}

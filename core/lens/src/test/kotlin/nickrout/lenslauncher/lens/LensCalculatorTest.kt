package nickrout.lenslauncher.lens

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

class LensCalculatorTest {

    private val screens = listOf(
        320 to 480,
        720 to 1280,
        1080 to 2400,
        1440 to 3120,
        2400 to 1080,
        1800 to 1800,
        400 to 2000,
    )
    private val counts = listOf(0, 1, 2, 3, 7, 25, 64, 100, 151, 320)

    @Test
    fun calculateGrid_matchesLegacy() {
        for ((w, h) in screens) {
            for (n in counts) {
                for (size in listOf(26f, 47.25f, 144f)) {
                    val legacy = LegacyLensOracle.calculateGrid(w, h, n, size)
                    val grid = LensCalculator.calculateGrid(w, h, n, size)
                    val label = "w=$w h=$h n=$n size=$size"
                    assertWithMessage(label).that(grid.itemCount).isEqualTo(legacy[0].toInt())
                    assertWithMessage(label).that(grid.columns).isEqualTo(legacy[1].toInt())
                    assertWithMessage(label).that(grid.rows).isEqualTo(legacy[2].toInt())
                    assertWithMessage(label).that(grid.itemSize).isEqualTo(legacy[3])
                    assertWithMessage(label).that(grid.spacingHorizontal).isWithin(EPS).of(legacy[4])
                    assertWithMessage(label).that(grid.spacingVertical).isWithin(EPS).of(legacy[5])
                }
            }
        }
    }

    @Test
    fun calculateGrid_fitsEveryItem() {
        for ((w, h) in screens) {
            for (n in counts) {
                val grid = LensCalculator.calculateGrid(w, h, n, 30f)
                assertWithMessage("w=$w h=$h n=$n").that(grid.columns * grid.rows).isAtLeast(n)
            }
        }
    }

    @Test
    fun optimalSquareSize_matchesLegacy() {
        for ((w, h) in screens) {
            for (n in counts.filter { it > 0 }) {
                assertThat(LensCalculator.optimalSquareSize(w, h, n))
                    .isEqualTo(LegacyLensOracle.calculateOptimalSquareSize(w, h, n))
            }
        }
    }

    @Test
    fun shiftAndScale_matchLegacy() {
        val boundary = 1080f
        for (lens in listOf(-1f, 0f, 1f, 200f, 540f, 1079f, 1080f)) {
            for (item in listOf(0f, 10f, 300f, 540f, 900f, 1080f)) {
                for (multiplier in listOf(0f, 0.25f, 1f)) {
                    for (distortion in listOf(0.5f, 2.5f, 5f)) {
                        assertThat(LensCalculator.shiftPoint(lens, item, boundary, multiplier, distortion))
                            .isEqualTo(LegacyLensOracle.shiftPoint(lens, item, boundary, multiplier, distortion))
                        for (scale in listOf(1f, 2f, 3.5f)) {
                            assertThat(
                                LensCalculator.scalePoint(lens, item, 48f, boundary, multiplier, distortion, scale),
                            )
                                .isEqualTo(
                                    LegacyLensOracle.scalePoint(
                                        lens,
                                        item,
                                        48f,
                                        boundary,
                                        multiplier,
                                        distortion,
                                        scale,
                                    ),
                                )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun shiftPoint_withoutLens_isIdentity() {
        assertThat(LensCalculator.shiftPoint(-1f, 123f, 500f, 1f, 2.5f)).isEqualTo(123f)
    }

    @Test
    fun shiftPoint_withZeroMultiplier_isIdentity() {
        assertThat(LensCalculator.shiftPoint(250f, 123f, 500f, 0f, 2.5f)).isWithin(EPS).of(123f)
    }

    @Test
    fun shiftPoint_pushesItemsAwayFromLens() {
        val shifted = LensCalculator.shiftPoint(250f, 200f, 500f, 1f, 2.5f)
        assertThat(shifted).isLessThan(200f)
    }

    private companion object {
        const val EPS = 1e-4f
    }

    /** The furthest any item moves, as a fraction of the boundary, found by sampling [LensCalculator.shiftPoint]. */
    private fun largestShift(distortion: Float): Float {
        val boundary = 1000f
        return (0..1000).maxOf { x -> LensCalculator.shiftPoint(0f, x.toFloat(), boundary, 1f, distortion) - x } /
            boundary
    }

    @Test
    fun distortionForProgress_endsAtNoneAndTheFullLens() {
        for (distortion in listOf(0.5f, 2.5f, 5f)) {
            assertThat(LensCalculator.distortionForProgress(0f, distortion)).isEqualTo(0f)
            assertThat(LensCalculator.distortionForProgress(-0.1f, distortion)).isEqualTo(0f)
            assertThat(LensCalculator.distortionForProgress(1f, distortion)).isWithin(1e-4f).of(distortion)
        }
        assertThat(LensCalculator.distortionForProgress(0.5f, 0f)).isEqualTo(0f)
    }

    @Test
    fun distortionForProgress_movesIconsInProportionToProgress() {
        for (distortion in listOf(0.5f, 2.5f, 5f)) {
            val full = largestShift(distortion)
            for (progress in listOf(0.1f, 0.25f, 0.5f, 0.75f, 1.03f, 1.2f)) {
                val shift = largestShift(LensCalculator.distortionForProgress(progress, distortion))
                assertWithMessage("D=$distortion p=$progress").that(shift).isWithin(0.002f).of(progress * full)
            }
        }
    }

    @Test
    fun distortionForProgress_staysFiniteForLargeOvershoot() {
        assertThat(LensCalculator.distortionForProgress(10f, 5f).isFinite()).isTrue()
    }

    @Test
    fun fullGridCount_fillsEveryRowAndColumn() {
        for ((w, h) in screens) {
            for (target in listOf(25, 64, 100, 151)) {
                val count = LensCalculator.fullGridCount(w, h, target)
                val grid = LensCalculator.calculateGrid(w, h, count, 0f)
                assertWithMessage("w=$w h=$h target=$target").that(grid.columns * grid.rows).isEqualTo(count)
                assertWithMessage("w=$w h=$h target=$target").that(count).isIn(target / 2..target * 3 / 2)
            }
        }
    }

    @Test
    fun fullGridCount_keepsACountThatAlreadyFills() {
        val grid = LensCalculator.calculateGrid(1000, 1000, 100, 0f)
        assertThat(grid.columns * grid.rows).isEqualTo(100)
        assertThat(LensCalculator.fullGridCount(1000, 1000, 100)).isEqualTo(100)
    }
}

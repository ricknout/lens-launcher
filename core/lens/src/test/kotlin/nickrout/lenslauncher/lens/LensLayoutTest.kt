package nickrout.lenslauncher.lens

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

class LensLayoutTest {

    private data class Case(val w: Int, val h: Int, val insets: IntArray, val count: Int, val size: Float)

    private val cases = listOf(
        Case(1080, 2400, intArrayOf(0, 84, 0, 48), 120, 47.25f),
        Case(720, 1280, intArrayOf(0, 0, 0, 0), 37, 36f),
        Case(2400, 1080, intArrayOf(120, 0, 120, 0), 200, 40f),
        Case(1080, 2400, intArrayOf(0, 0, 0, 0), 1, 47.25f),
        Case(1080, 2400, intArrayOf(0, 0, 0, 0), 0, 47.25f),
    )

    @Test
    fun compute_matchesLegacyDrawGrid() {
        val layout = LensLayout()
        val multipliers = listOf(0f, 0.5f, 1f)
        val lensSettings = listOf(2.5f to 1f, 0.5f to 3.5f, 5f to 2f)
        for (case in cases) {
            val touches = listOf(-Float.MAX_VALUE to -Float.MAX_VALUE, 0f to 0f) +
                (1..9).flatMap { i -> (1..9).map { j -> case.w * i / 10f to case.h * j / 10f } }
            for ((tx, ty) in touches) {
                for (multiplier in multipliers) {
                    for ((distortion, scale) in lensSettings) {
                        assertMatchesLegacy(layout, case, tx, ty, multiplier, distortion, scale)
                    }
                }
            }
        }
    }

    private fun assertMatchesLegacy(
        layout: LensLayout,
        case: Case,
        tx: Float,
        ty: Float,
        multiplier: Float,
        distortion: Float,
        scale: Float,
    ) {
        val legacy = LegacyLensOracle.drawGrid(
            case.w, case.h, case.insets, case.count, case.size, tx, ty, multiplier, distortion, scale,
        )
        val grid = LensCalculator.calculateGrid(
            case.w - case.insets[0] - case.insets[2],
            case.h - case.insets[1] - case.insets[3],
            case.count,
            case.size,
        )
        val selected = layout.compute(
            grid,
            viewWidth = case.w.toFloat(),
            viewHeight = case.h.toFloat(),
            insetLeft = case.insets[0].toFloat(),
            insetTop = case.insets[1].toFloat(),
            touchX = tx,
            touchY = ty,
            multiplier = multiplier,
            config = LensConfig(case.size, distortion, scale),
        )
        val label = "$case touch=($tx,$ty) m=$multiplier d=$distortion s=$scale"
        assertWithMessage(label).that(selected).isEqualTo(legacy.selectIndex)
        for (i in 0 until case.count * 4) {
            assertWithMessage("$label rect[$i]").that(layout.rects[i]).isWithin(1e-3f).of(legacy.rects[i])
        }
    }

    @Test
    fun compute_withoutLens_placesItemsOnEquispacedGrid() {
        val layout = LensLayout()
        val grid = LensCalculator.calculateGrid(1000, 1000, 4, 100f)
        val selected = layout.compute(grid, 1000f, 1000f, 0f, 0f, -1f, -1f, 0f, LensConfig(100f, 2.5f, 1f))
        assertThat(selected).isEqualTo(-1)
        assertThat(grid.columns).isEqualTo(2)
        // spacing = (1000 - 2*100) / 3
        val s = 800f / 3f
        assertThat(layout.rects.copyOf(4).toList()).containsExactly(s, s, s + 100f, s + 100f).inOrder()
    }

    @Test
    fun hitTest_agreesWithComputeSelection() {
        val layout = LensLayout()
        val grid = LensCalculator.calculateGrid(1080, 2400, 80, 47f)
        val config = LensConfig(47f, 2.5f, 2f)
        for (tx in listOf(100f, 540f, 1000f)) {
            for (ty in listOf(150f, 1200f, 2300f)) {
                val selected = layout.compute(grid, 1080f, 2400f, 0f, 0f, tx, ty, 1f, config)
                assertThat(layout.hitTest(tx, ty)).isEqualTo(selected)
            }
        }
    }

    @Test
    fun compute_fullLens_magnifiesItemUnderTouch() {
        val layout = LensLayout()
        val grid = LensCalculator.calculateGrid(1080, 2400, 80, 47f)
        val config = LensConfig(47f, 2.5f, 2f)
        layout.compute(grid, 1080f, 2400f, 0f, 0f, -1f, -1f, 0f, config)
        val target = 37
        val cx = (layout.rects[target * 4] + layout.rects[target * 4 + 2]) / 2f
        val cy = (layout.rects[target * 4 + 1] + layout.rects[target * 4 + 3]) / 2f

        val index = layout.compute(grid, 1080f, 2400f, 0f, 0f, cx, cy, 1f, config)

        assertThat(index).isEqualTo(target)
        val width = layout.rects[index * 4 + 2] - layout.rects[index * 4]
        assertThat(width).isGreaterThan(47f)
    }
}

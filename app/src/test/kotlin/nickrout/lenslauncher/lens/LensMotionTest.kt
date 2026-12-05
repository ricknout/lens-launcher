package nickrout.lenslauncher.lens

import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import nickrout.lenslauncher.data.settings.LauncherSettings
import org.junit.Test

class LensMotionTest {

    private val zero = AnimationVector1D(0f)
    private val one = AnimationVector1D(1f)

    /** Samples the lens spring from 0 to 1 every millisecond for two seconds. */
    private fun trajectory(durationMs: Int, dampingRatio: Float = LENS_DAMPING_RATIO): List<Float> {
        val spec = lensSpring<Float>(durationMs, dampingRatio = dampingRatio).vectorize(Float.VectorConverter)
        return (0..2000).map { ms -> spec.getValueFromNanos(ms * 1_000_000L, zero, one, zero).value }
    }

    @Test
    fun arrivesAfterExactlyTheConfiguredDuration() {
        val range = LauncherSettings.ANIMATION_DURATION_RANGE
        for (ratio in listOf(LENS_DAMPING_RATIO, LENS_STRENGTH_DAMPING_RATIO)) {
            for (duration in range.first..range.last step 50) {
                val arrival = trajectory(duration, ratio).indexOfFirst { it >= 1f }
                assertWithMessage("arrival for $duration ms at ζ $ratio").that(arrival).isIn(duration - 3..duration + 3)
            }
        }
    }

    @Test
    fun overshootsALittleThenSettles() {
        val path = trajectory(LauncherSettings.DEFAULT_ANIMATION_DURATION_MS)
        assertThat(path.max()).isIn(com.google.common.collect.Range.open(1.01f, 1.05f))
        assertThat(path.last()).isWithin(0.001f).of(1f)
    }

    @Test
    fun homeLensStrength_overshootsVisiblyThenSettles() {
        val path = trajectory(LauncherSettings.DEFAULT_ANIMATION_DURATION_MS, LENS_STRENGTH_DAMPING_RATIO)
        assertThat(path.max()).isIn(com.google.common.collect.Range.open(1.12f, 1.2f))
        assertThat(path.last()).isWithin(0.001f).of(1f)
    }

    @Test
    fun keepsTheSameBounceAtEveryDuration() {
        assertThat(lensSpring<Float>(100).dampingRatio).isEqualTo(Spring.DampingRatioLowBouncy)
        assertThat(lensSpring<Float>(400).dampingRatio).isEqualTo(Spring.DampingRatioLowBouncy)
        // Arrival time scales with 1/√stiffness, so doubling the duration quarters the stiffness.
        assertThat(lensSpringStiffness(400)).isWithin(0.01f).of(lensSpringStiffness(200) / 4)
    }
}

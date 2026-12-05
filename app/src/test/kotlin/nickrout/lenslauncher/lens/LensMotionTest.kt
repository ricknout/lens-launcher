package nickrout.lenslauncher.lens

import androidx.compose.animation.core.Spring
import com.google.common.truth.Truth.assertThat
import nickrout.lenslauncher.data.settings.LauncherSettings
import org.junit.Test

class LensMotionTest {

    @Test
    fun defaultDuration_isComposesDefaultStiffness_withALittleBounce() {
        val spec = lensSpring<Float>(LauncherSettings.DEFAULT_ANIMATION_DURATION_MS)
        assertThat(spec.stiffness).isEqualTo(Spring.StiffnessMedium)
        assertThat(spec.dampingRatio).isEqualTo(Spring.DampingRatioLowBouncy)
    }

    @Test
    fun longerDurations_giveSofterSprings() {
        val fast = lensSpring<Float>(LauncherSettings.ANIMATION_DURATION_RANGE.first).stiffness
        val slow = lensSpring<Float>(LauncherSettings.ANIMATION_DURATION_RANGE.last).stiffness
        assertThat(fast).isGreaterThan(Spring.StiffnessMedium)
        assertThat(slow).isLessThan(Spring.StiffnessMedium)
        // Settle time scales with 1/√stiffness, so doubling the duration quarters the stiffness.
        assertThat(lensSpring<Float>(400).stiffness).isWithin(0.01f).of(Spring.StiffnessMedium / 4)
    }
}

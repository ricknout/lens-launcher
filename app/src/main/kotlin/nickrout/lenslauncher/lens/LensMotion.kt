package nickrout.lenslauncher.lens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.sqrt

/** For the lens's position in the settings preview: about 3% overshoot before settling. */
const val LENS_DAMPING_RATIO = Spring.DampingRatioLowBouncy

/**
 * For the lens growing in place on the home screen: about 16% overshoot. An overshoot is a fraction of the distance
 * travelled. In the preview the lens glides back to the centre, so 3% of that glide moves nearby icons by tens of
 * pixels. Growing in place, icons travel only their own shift, so 3% would be 2 or 3 px. Since the growth is
 * animated by visible movement (see [LensEngine.compute]), this ratio's overshoot shows in full.
 */
const val LENS_GROWTH_DAMPING_RATIO = Spring.DampingRatioMediumBouncy

/**
 * The spring that moves the lens: its growth on the home screen and its position in the settings preview.
 *
 * Its stiffness is chosen so the spring first arrives at its target after exactly [animationDurationMs], as the
 * animation duration setting promises; the overshoot then settles after that. For an underdamped spring with
 * damping ratio ζ and natural frequency ω, first arrival happens at (π − arccos ζ) / (ω√(1 − ζ²)).
 */
fun <T> lensSpring(
    animationDurationMs: Int,
    visibilityThreshold: T? = null,
    dampingRatio: Float = LENS_DAMPING_RATIO,
): SpringSpec<T> = spring(
    dampingRatio = dampingRatio,
    stiffness = lensSpringStiffness(animationDurationMs, dampingRatio),
    visibilityThreshold = visibilityThreshold,
)

/** Stiffness (for unit mass) of a spring with [dampingRatio] that first reaches its target in [durationMs]. */
fun lensSpringStiffness(durationMs: Int, dampingRatio: Float = LENS_DAMPING_RATIO): Float {
    val zeta = dampingRatio.toDouble()
    val seconds = durationMs.coerceAtLeast(1) / 1000.0
    val omega = (PI - acos(zeta)) / (seconds * sqrt(1 - zeta * zeta))
    return (omega * omega).toFloat()
}

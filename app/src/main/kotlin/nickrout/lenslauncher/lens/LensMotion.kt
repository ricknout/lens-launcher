package nickrout.lenslauncher.lens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.sqrt

/** For the lens's position, as in the settings preview: about 3% overshoot before settling. */
const val LENS_DAMPING_RATIO = Spring.DampingRatioLowBouncy

/**
 * For the lens's strength on the home screen: about 16% overshoot. The same 3% as the preview would be invisible
 * there. In the preview the spring moves the lens itself, and a small overshoot of its position moves nearby icons
 * several times as far. On the home screen it moves the lens's strength from 0 to 1, and 3% more strength shifts
 * icons by only a couple of dp. This bouncier ratio gives the home lens a visible bounce like the preview's.
 */
const val LENS_STRENGTH_DAMPING_RATIO = Spring.DampingRatioMediumBouncy

/**
 * The spring that moves the lens, on the home screen and in the settings preview.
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

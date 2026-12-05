package nickrout.lenslauncher.lens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.sqrt

/** About 3% overshoot before settling. */
const val LENS_DAMPING_RATIO = Spring.DampingRatioLowBouncy

/**
 * The spring that moves the lens: its strength on the home screen and its position in the settings preview. Both
 * animate how far icons visibly move (see [LensEngine.compute]), so the same spring looks the same in both places.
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

package nickrout.lenslauncher.lens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.sqrt

/** Slightly bouncy: about 3% overshoot before settling. */
const val LENS_DAMPING_RATIO = Spring.DampingRatioLowBouncy

/**
 * The spring that moves the lens, shared by the home screen and the settings preview so both feel the same.
 *
 * Its stiffness is chosen so the spring first arrives at its target after exactly [animationDurationMs], as the
 * animation duration setting promises; the small overshoot then settles after that. For an underdamped spring with
 * damping ratio ζ and natural frequency ω, first arrival happens at (π − arccos ζ) / (ω√(1 − ζ²)).
 */
fun <T> lensSpring(animationDurationMs: Int, visibilityThreshold: T? = null): SpringSpec<T> = spring(
    dampingRatio = LENS_DAMPING_RATIO,
    stiffness = lensSpringStiffness(animationDurationMs),
    visibilityThreshold = visibilityThreshold,
)

/** Stiffness (for unit mass) of a [LENS_DAMPING_RATIO] spring that first reaches its target in [durationMs]. */
fun lensSpringStiffness(durationMs: Int): Float {
    val zeta = LENS_DAMPING_RATIO.toDouble()
    val seconds = durationMs.coerceAtLeast(1) / 1000.0
    val omega = (PI - acos(zeta)) / (seconds * sqrt(1 - zeta * zeta))
    return (omega * omega).toFloat()
}

package nickrout.lenslauncher.lens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import nickrout.lenslauncher.data.settings.LauncherSettings

/**
 * The spring that moves the lens, shared by the home screen and the settings preview so both feel the same.
 *
 * It is critically damped (no overshoot) and its stiffness follows the animation duration setting: the default
 * duration gives [Spring.StiffnessMedium], Compose's default spring, and settle time scales with the duration
 * because a spring's settle time is proportional to 1/√stiffness.
 */
fun <T> lensSpring(animationDurationMs: Int, visibilityThreshold: T? = null): SpringSpec<T> {
    val ratio = LauncherSettings.DEFAULT_ANIMATION_DURATION_MS.toFloat() / animationDurationMs.coerceAtLeast(1)
    return spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium * ratio * ratio,
        visibilityThreshold = visibilityThreshold,
    )
}

package nickrout.lenslauncher.settings.pro

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.lens.LensCalculator
import nickrout.lenslauncher.lens.LensEngine
import nickrout.lenslauncher.lens.LensInsets
import nickrout.lenslauncher.lens.toLensStyle

/**
 * Behind the Pro screen: a full grid of dots, with the lens drifting slowly over them on a looping path, in [color]
 * (faint, so it stays behind the text). It holds still when Android's animations are off.
 */
@Composable
fun LensBackdrop(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.let { colors ->
        // Secondary fades faster into a light background than a dark one, so the light theme draws it a little stronger.
        val light = colors.background.luminance() > HALF_LUMINANCE
        colors.secondary.copy(alpha = if (light) LIGHT_ALPHA else DARK_ALPHA)
    },
) {
    val context = LocalContext.current
    val animated = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    val phase: State<Float> = if (animated) {
        rememberInfiniteTransition(label = "lens backdrop").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(PERIOD_MS, easing = LinearEasing), RepeatMode.Restart),
            label = "lens path",
        )
    } else {
        remember { mutableFloatStateOf(STILL_PHASE) }
    }
    // Magnified as well as spread, unlike the default lens, so it reads as a lens from across the page.
    val style = LauncherSettings(scaleFactor = SCALE).toLensStyle(MaterialTheme.colorScheme)
    val dotPx = with(LocalDensity.current) { DOT_SIZE.toPx() }
    val engine = remember { LensEngine() }
    Canvas(modifier.fillMaxSize()) {
        val area = IntSize(size.width.toInt(), size.height.toInt())
        if (area.width <= 0 || area.height <= 0) return@Canvas
        // About one dot per cell of this size, rounded to a count that fills the screen with no ragged last row.
        val count = LensCalculator.fullGridCount(
            area.width,
            area.height,
            ((size.width / (dotPx * SPACING)) * (size.height / (dotPx * SPACING))).toInt(),
        )
        // A slow figure of eight around the middle, so the lens wanders without leaving the screen.
        val angle = 2 * PI * phase.value
        val touch = Offset(
            size.width * (0.5f + 0.3f * sin(angle).toFloat()),
            size.height * (0.5f + 0.25f * sin(2 * angle + PI / 3).toFloat() * cos(angle / 2).toFloat()),
        )
        engine.compute(count, area, LensInsets(), dotPx, touch, 1f, style)
        val rects = engine.rects
        for (i in 0 until engine.itemCount) {
            val o = i * 4
            val width = rects[o + 2] - rects[o]
            val height = rects[o + 3] - rects[o + 1]
            drawCircle(
                color,
                radius = min(width, height) / 2,
                center = Offset(rects[o] + width / 2, rects[o + 1] + height / 2),
            )
        }
    }
}

/** How faint the dots are, over the dark theme's background. */
private const val DARK_ALPHA = 0.04f

/** How faint the dots are, over the light theme's background. */
private const val LIGHT_ALPHA = 0.05f

/** Above this luminance, the page's background is light. */
private const val HALF_LUMINANCE = 0.5f

/** A dot at rest, and how many dot widths apart they sit. */
private val DOT_SIZE = 12.dp
private const val SPACING = 4f

/** How much the lens magnifies the dots beneath it. */
private const val SCALE = 3f

/** One loop of the lens's path. */
private const val PERIOD_MS = 40_000

/** Where the lens rests with animations off: off center, over the open space beside the features. */
private const val STILL_PHASE = 0.2f

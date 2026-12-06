package nickrout.lenslauncher.lens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.launch
import nickrout.lenslauncher.data.settings.IconShape

/**
 * A live preview of the lens over about [itemCount] items in the chosen icon shape, with the lens fully raised. The lens rests in the
 * center and follows a drag, springing back on release.
 */
@Composable
fun LensPreview(
    style: LensStyle,
    color: Color,
    contentDescription: String,
    modifier: Modifier = Modifier,
    itemCount: Int = 100,
) {
    val engine = remember { LensEngine() }
    val scope = rememberCoroutineScope()
    var size by remember { mutableStateOf(IntSize.Zero) }
    val offset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val iconSizePx = with(LocalDensity.current) { style.iconSize.toPx() }
    val currentDuration by rememberUpdatedState(style.animationDurationMs)
    fun returnSpec() = lensSpring(currentDuration, Offset.VisibilityThreshold)
    // One path at the shape's native size, scaled into each item's rect so drawing allocates nothing per frame.
    val shapePath = rememberShapePath(style.iconShape, IconShape.VIEWPORT)

    // A full rectangle of dots, with no partly empty last row.
    val count = remember(size, itemCount) { LensCalculator.fullGridCount(size.width, size.height, itemCount) }

    Canvas(
        modifier
            // Near an edge the lens squeezes outer items' centers onto the boundary, so half of each would spill
            // past it; the screen's edge hides that on the home screen, so clip to match here.
            .clipToBounds()
            .onSizeChanged { size = it }
            .semantics { this.contentDescription = contentDescription }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { scope.launch { offset.animateTo(Offset.Zero, returnSpec()) } },
                    onDragCancel = { scope.launch { offset.animateTo(Offset.Zero, returnSpec()) } },
                ) { change, drag ->
                    change.consume()
                    scope.launch { offset.snapTo(offset.value + drag) }
                }
            },
    ) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val touch = (center + offset.value).let {
            Offset(it.x.coerceIn(0f, this.size.width), it.y.coerceIn(0f, this.size.height))
        }
        engine.compute(count, size, LensInsets(), iconSizePx, touch, 1f, style)
        val rects = engine.rects
        for (i in 0 until count) {
            val o = i * 4
            val scale = (rects[o + 2] - rects[o]) / IconShape.VIEWPORT
            withTransform({
                translate(rects[o], rects[o + 1])
                scale(scale, scale, pivot = Offset.Zero)
            }) {
                drawPath(shapePath, color)
            }
        }
    }
}

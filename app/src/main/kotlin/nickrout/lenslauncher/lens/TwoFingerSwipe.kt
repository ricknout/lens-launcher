package nickrout.lenslauncher.lens

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** How soon after the first finger a second must touch down for the two to swipe together. */
const val TWO_FINGER_WINDOW_MS = 150L

/** How far two fingers move up or down, together, to swipe. */
internal val TWO_FINGER_SWIPE_DISTANCE = 48.dp

/** The midpoint of these pointers. */
internal fun List<PointerInputChange>.midpoint(): Offset =
    fold(Offset.Zero) { sum, change -> sum + change.position } / size.toFloat()

/** Home's pages, dragged sideways by two fingers as one finger drags a pager. */
interface PageDrag {
    /** The fingers moved [dx] px sideways. */
    fun onDrag(dx: Float)

    /** They lifted, moving sideways at [velocityX] px a second. */
    fun onRelease(velocityX: Float)
}

/**
 * Two fingers that touched down together, from [start] (their midpoint). Once they move past [slop] they're locked to
 * one direction, as a pager or a list locks a drag: up or down, past [swipeDistance], calls [onSwipeUp] or
 * [onSwipeDown] through [swipe] (once); sideways drags [pageDrag], if there is one, until every finger lifts.
 */
internal class TwoFingerGesture(
    private val start: Offset,
    private val slop: Float,
    private val swipeDistance: Float,
    private val onSwipeUp: (() -> Unit)?,
    private val onSwipeDown: (() -> Unit)?,
    private val pageDrag: PageDrag?,
    private val swipe: (() -> Unit) -> Unit = { it() },
) {
    private var sideways: Boolean? = null
    private var swiped = false
    private var dragged = 0f
    private val velocity = VelocityTracker()

    /** Follows [event]. @return false once every finger has lifted */
    fun onEvent(event: PointerEvent): Boolean {
        val pressed = event.changes.filter { it.pressed }
        if (pressed.isEmpty()) {
            if (sideways == true) pageDrag?.onRelease(velocity.calculateVelocity().x)
            return false
        }
        if (sideways == null && pressed.size >= 2) {
            val moved = pressed.midpoint() - start
            if (moved.getDistance() > slop) sideways = pageDrag != null && abs(moved.x) > abs(moved.y)
        }
        when (sideways) {
            true -> {
                // Only fingers down before and after count, so one lifting or landing doesn't jump the pages.
                val moving = event.changes.filter { it.pressed && it.previousPressed }
                if (moving.isNotEmpty()) {
                    val dx = moving.sumOf { (it.position.x - it.previousPosition.x).toDouble() }.toFloat() / moving.size
                    dragged += dx
                    velocity.addPosition(moving.maxOf { it.uptimeMillis }, Offset(dragged, 0f))
                    if (dx != 0f) pageDrag?.onDrag(dx)
                }
            }

            false -> if (!swiped && pressed.size >= 2) {
                val moved = pressed.midpoint() - start
                if (abs(moved.y) > swipeDistance && abs(moved.y) > abs(moved.x)) {
                    swiped = true
                    (if (moved.y < 0) onSwipeUp else onSwipeDown)?.let(swipe)
                }
            }

            null -> Unit
        }
        return true
    }
}

/**
 * Two-finger swipes over content with touches of its own, such as the widgets page: two fingers that touch down
 * together (the second within [TWO_FINGER_WINDOW_MS]) and move up or down call [onSwipeUp] or [onSwipeDown], or
 * sideways drag [pageDrag] (see [TwoFingerGesture]). It sees each touch before the content does. Once two fingers
 * land together it takes the touch until they lift, so the content (a widget, the page's scroll) is cancelled rather
 * than also acting on it. Every other touch, including a second finger that lands later, passes through untouched.
 *
 * The lens finds its swipes in its own gesture loop instead, since it must also keep them from raising the lens.
 */
fun Modifier.twoFingerSwipes(onSwipeUp: (() -> Unit)?, onSwipeDown: (() -> Unit)?, pageDrag: PageDrag?): Modifier {
    if (onSwipeUp == null && onSwipeDown == null && pageDrag == null) return this
    return pointerInput(onSwipeUp, onSwipeDown, pageDrag) {
        val distance = TWO_FINGER_SWIPE_DISTANCE.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var gesture: TwoFingerGesture? = null
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val pressed = event.changes.filter { it.pressed }
                if (pressed.isEmpty() && gesture == null) break
                if (gesture == null) {
                    val late = event.changes.maxOf { it.uptimeMillis } - down.uptimeMillis
                    // A lone finger, or one joined too late, is the content's.
                    if (late > TWO_FINGER_WINDOW_MS) break
                    if (pressed.size < 2) continue
                    gesture = TwoFingerGesture(
                        pressed.midpoint(),
                        viewConfiguration.touchSlop,
                        distance,
                        onSwipeUp,
                        onSwipeDown,
                        pageDrag,
                    )
                }
                event.changes.forEach { it.consume() }
                if (!gesture.onEvent(event)) break
            }
        }
    }
}

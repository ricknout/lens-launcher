package nickrout.lenslauncher.lens

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** How soon after the first finger a second must touch down for the two to swipe together. */
const val TWO_FINGER_WINDOW_MS = 150L

/** How far two fingers move up or down, together, to swipe. */
internal val TWO_FINGER_SWIPE_DISTANCE = 48.dp

/** The midpoint of these pointers. */
internal fun List<PointerInputChange>.midpoint(): Offset =
    fold(Offset.Zero) { sum, change -> sum + change.position } / size.toFloat()

/**
 * Two-finger swipes over content with touches of its own, such as the widgets page: two fingers that touch down
 * together (the second within [TWO_FINGER_WINDOW_MS]) and move [TWO_FINGER_SWIPE_DISTANCE] up or down call
 * [onSwipeUp] or [onSwipeDown]. It sees each touch before the content does. Once two fingers land together it takes
 * the touch until they lift, so the content (a widget, the page's scroll) is cancelled rather than also acting on
 * it. Every other touch, including a second finger that lands later, passes through untouched.
 *
 * The lens finds its swipes in its own gesture loop instead, since it must also keep them from raising the lens.
 */
fun Modifier.twoFingerSwipes(onSwipeUp: (() -> Unit)?, onSwipeDown: (() -> Unit)?): Modifier {
    if (onSwipeUp == null && onSwipeDown == null) return this
    return pointerInput(onSwipeUp, onSwipeDown) {
        val distance = TWO_FINGER_SWIPE_DISTANCE.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var start: Offset? = null
            var swiped = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val pressed = event.changes.filter { it.pressed }
                if (pressed.isEmpty()) break
                if (start == null) {
                    val late = event.changes.maxOf { it.uptimeMillis } - down.uptimeMillis
                    // A lone finger, or one joined too late, is the content's.
                    if (late > TWO_FINGER_WINDOW_MS) break
                    if (pressed.size < 2) continue
                    start = pressed.midpoint()
                }
                event.changes.forEach { it.consume() }
                if (!swiped && pressed.size >= 2) {
                    val moved = pressed.midpoint() - start
                    if (abs(moved.y) > distance && abs(moved.y) > abs(moved.x)) {
                        swiped = true
                        (if (moved.y < 0) onSwipeUp else onSwipeDown)?.invoke()
                    }
                }
            }
        }
    }
}

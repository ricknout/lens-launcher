package nickrout.lenslauncher.lens

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.theme.BodyStyle

/** One app as the lens draws it. */
@Stable
data class LensItem(val key: AppKey, val label: String, val icon: Bitmap, val isNew: Boolean = false)

/** Mutable gesture state shared between pointer handling and drawing. */
@Stable
internal class LensGestureState {
    var touch: Offset? by mutableStateOf(null)
    var moving: Boolean by mutableStateOf(false)
    var hiding: Boolean = false
    var size: IntSize by mutableStateOf(IntSize.Zero)
}

/**
 * The equispaced app grid with the graphical fisheye lens.
 *
 * Touch down then drag past the touch slop to raise the lens; release to lower it and launch the app beneath.
 * A tap without dragging launches the app under the finger straight away.
 *
 * @param onLaunch called with the app and its resting bounds in this composable's coordinates
 * @param resetKey change to drop any in-progress lens, e.g. when Home is pressed
 */
@Composable
fun LensGrid(
    items: List<LensItem>,
    style: LensStyle,
    onLaunch: (LensItem, Rect) -> Unit,
    modifier: Modifier = Modifier,
    insets: LensInsets = LensInsets(),
    resetKey: Any? = null,
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val state = remember { LensGestureState() }
    // How far the lens is shown, by how far it visibly moves icons (see LensEngine.compute), so the preview's spring
    // looks the same here. Lower bound 0: the spring overshoots above 1 (the bounce) but must not go below 0, which
    // would invert the lens. Lowering stops as soon as it reaches 0, so the app launches without waiting to settle.
    val multiplier = remember { Animatable(0f).apply { updateBounds(lowerBound = 0f) } }
    val drawEngine = remember { LensEngine() }
    val touchEngine = remember { LensEngine() }
    val textMeasurer = rememberTextMeasurer()

    val currentItems by rememberUpdatedState(items)
    val currentStyle by rememberUpdatedState(style)
    val currentInsets by rememberUpdatedState(insets)
    val currentOnLaunch by rememberUpdatedState(onLaunch)
    val iconSizePx = with(density) { style.iconSize.toPx() }
    val touchSelectionSizePx = with(density) { TOUCH_SELECTION_SIZE.toPx() }
    val touchSelectionPath = rememberShapePath(style.iconShape, touchSelectionSizePx)
    val currentIconSizePx by rememberUpdatedState(iconSizePx)

    fun selectionAt(touch: Offset?, m: Float): Int = touchEngine.compute(
        currentItems.size,
        state.size,
        currentInsets,
        currentIconSizePx,
        touch,
        m,
        currentStyle,
    )

    fun launch(index: Int) {
        val item = currentItems.getOrNull(index) ?: return
        touchEngine.compute(currentItems.size, state.size, currentInsets, currentIconSizePx, null, 0f, currentStyle)
        currentOnLaunch(item, touchEngine.rect(index))
    }

    LaunchedEffect(resetKey) {
        multiplier.snapTo(0f)
        state.touch = null
        state.moving = false
        state.hiding = false
    }

    // Hover haptics: tick each time the finger enters an icon while the lens is up.
    LaunchedEffect(Unit) {
        snapshotFlow { if (state.moving) selectionAt(state.touch, multiplier.value) else -1 }
            .distinctUntilChanged()
            .collect { index ->
                if (index >= 0 && !state.hiding && currentStyle.hapticOnHover) view.hoverTick()
            }
    }

    // The settings body style (Google Sans Flex, 18sp), white with a soft shadow to read over any wallpaper.
    val labelStyle = BodyStyle.copy(
        color = Color.White,
        shadow = Shadow(
            color = Color(0x80000000),
            offset = Offset(1f, 1f) * density.density,
            blurRadius = density.density,
        ),
    )
    val iconPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG) }
    val iconRect = remember { RectF() }

    Box(modifier) {
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged { state.size = it }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (state.hiding) {
                            // An app is about to launch; ignore touches until the lens is down.
                            do {
                                val event = awaitPointerEvent()
                            } while (event.changes.any { it.pressed })
                            return@awaitEachGesture
                        }
                        val origin = down.position.nonNegative()
                        state.touch = origin
                        state.moving = false
                        var released = false
                        try {
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    released = true
                                    break
                                }
                                val position = change.position.nonNegative()
                                if (!state.moving && (position - origin).getDistance() > viewConfiguration.touchSlop) {
                                    state.moving = true
                                    scope.launch {
                                        multiplier.animateTo(1f, growthSpring(currentStyle.animationDurationMs))
                                    }
                                }
                                if (state.moving) {
                                    state.touch = position
                                    change.consume()
                                }
                            }
                        } finally {
                            val selected = if (released) selectionAt(state.touch, multiplier.value) else -1
                            if (selected >= 0 && currentStyle.hapticOnLaunch) view.confirmTick()
                            if (state.moving) {
                                state.hiding = true
                                scope.launch {
                                    multiplier.animateTo(0f, growthSpring(currentStyle.animationDurationMs))
                                    state.touch = null
                                    state.moving = false
                                    state.hiding = false
                                    if (selected >= 0) launch(selected)
                                }
                            } else {
                                state.touch = null
                                if (selected >= 0) launch(selected)
                            }
                        }
                    }
                },
        ) {
            drawBackground(style)
            val touch = state.touch
            val m = multiplier.value
            val selected = drawEngine.compute(items.size, state.size, insets, iconSizePx, touch, m, style)
            val rects = drawEngine.rects
            val canvas = drawContext.canvas.nativeCanvas
            val tagRadius = 3.dp.toPx()
            val tagMargin = 6.dp.toPx()
            for (i in items.indices) {
                val o = i * 4
                iconRect.set(rects[o], rects[o + 1], rects[o + 2], rects[o + 3])
                canvas.drawBitmap(items[i].icon, null, iconRect, iconPaint)
                if (style.showNewAppTag && items[i].isNew) {
                    val center = Offset(iconRect.centerX(), iconRect.bottom + tagMargin)
                    drawCircle(Color(0x80000000), tagRadius, center + Offset(1f, 1f) * density.density)
                    drawCircle(style.highlightColor, tagRadius, center)
                }
            }
            if (style.showTouchSelection && touch != null && m > 0f) {
                val half = touchSelectionSizePx / 2f
                translate(touch.x - half, touch.y - half) {
                    drawPath(
                        touchSelectionPath,
                        color = style.highlightColor.copy(alpha = m),
                        style = Stroke(width = 3.dp.toPx()),
                    )
                }
            }
            if (style.showNameOnHover && state.moving && selected >= 0 && m > 0f) {
                val layout = textMeasurer.measure(items[selected].label, labelStyle)
                val o = selected * 4
                val centerX = (rects[o] + rects[o + 2]) / 2f
                val x = (centerX - layout.size.width / 2f).coerceIn(
                    0f,
                    (size.width - layout.size.width).coerceAtLeast(0f),
                )
                val y = (rects[o + 1] - 8.dp.toPx() - layout.size.height).coerceAtLeast(0f)
                drawText(layout, topLeft = Offset(x, y), alpha = m)
            }
        }

        if (rememberTouchExplorationEnabled()) {
            AccessibleAppTargets(items, style, insets, iconSizePx, state.size, onClick = ::launch)
        }
    }
}

/**
 * Invisible, focusable targets over each icon's resting position, so screen-reader users can browse and
 * launch apps without the drag gesture.
 */
@Composable
private fun AccessibleAppTargets(
    items: List<LensItem>,
    style: LensStyle,
    insets: LensInsets,
    iconSizePx: Float,
    size: IntSize,
    onClick: (Int) -> Unit,
) {
    val engine = remember { LensEngine() }
    if (size == IntSize.Zero) return
    engine.compute(items.size, size, insets, iconSizePx, null, 0f, style)
    val iconSizeDp = with(LocalDensity.current) { iconSizePx.toDp() }
    items.forEachIndexed { index, item ->
        val rect = engine.rect(index)
        Box(
            Modifier
                .offset { IntOffset(rect.left.roundToInt(), rect.top.roundToInt()) }
                .size(iconSizeDp)
                .semantics { contentDescription = item.label }
                .clickable(role = Role.Button) { onClick(index) },
        )
    }
}

@Composable
private fun rememberTouchExplorationEnabled(): Boolean {
    val context = LocalContext.current
    val manager = remember { context.getSystemService(AccessibilityManager::class.java) }
    var enabled by remember { mutableStateOf(manager?.isTouchExplorationEnabled == true) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { enabled = it }
        manager?.addTouchExplorationStateChangeListener(listener)
        onDispose { manager?.removeTouchExplorationStateChangeListener(listener) }
    }
    return enabled
}

private fun DrawScope.drawBackground(style: LensStyle) {
    val background = style.backgroundColor
    if (background != null) {
        drawRect(background)
    } else {
        // A light scrim keeps status/navigation icons and labels legible over any wallpaper.
        val scrim = Color.Black.copy(alpha = 0.25f)
        val band = size.height * 0.15f
        drawRect(Brush.verticalGradient(listOf(scrim, Color.Transparent), endY = band))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, scrim), startY = size.height - band))
    }
}

private fun Offset.nonNegative() = Offset(x.coerceAtLeast(0f), y.coerceAtLeast(0f))

private fun View.hoverTick() {
    val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
    } else {
        HapticFeedbackConstants.CLOCK_TICK
    }
    performHapticFeedback(constant)
}

private fun View.confirmTick() {
    val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        HapticFeedbackConstants.CONFIRM
    } else {
        HapticFeedbackConstants.VIRTUAL_KEY
    }
    performHapticFeedback(constant)
}

/** Size of the outline drawn around the finger when touch selection is shown. */
private val TOUCH_SELECTION_SIZE = 100.dp

/** The lens's growth spring; see [LENS_GROWTH_DAMPING_RATIO] for why it's bouncier than the preview's. */
private fun growthSpring(durationMs: Int) = lensSpring<Float>(durationMs, dampingRatio = LENS_GROWTH_DAMPING_RATIO)

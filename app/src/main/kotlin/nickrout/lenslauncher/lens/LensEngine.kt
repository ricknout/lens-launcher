package nickrout.lenslauncher.lens

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize

/** Insets, in pixels, that the grid keeps clear of. */
data class LensInsets(val left: Float = 0f, val top: Float = 0f, val right: Float = 0f, val bottom: Float = 0f)

/** Memoizes the grid and runs [LensLayout] for one surface. Not thread-safe; use from the UI thread. */
class LensEngine {

    private val layout = LensLayout()
    private var grid: Grid? = null
    private var cachedCount = -1
    private var cachedSize = IntSize.Zero
    private var cachedInsets = LensInsets()
    private var cachedIconSizePx = -1f

    fun grid(count: Int, size: IntSize, insets: LensInsets, iconSizePx: Float): Grid {
        val cached = grid
        if (cached != null && count == cachedCount && size == cachedSize && insets == cachedInsets &&
            iconSizePx == cachedIconSizePx
        ) {
            return cached
        }
        return LensCalculator.calculateGrid(
            width = (size.width - insets.left - insets.right).toInt(),
            height = (size.height - insets.top - insets.bottom).toInt(),
            itemCount = count,
            itemSize = iconSizePx,
        ).also {
            grid = it
            cachedCount = count
            cachedSize = size
            cachedInsets = insets
            cachedIconSizePx = iconSizePx
        }
    }

    /**
     * Lays every item out under the lens; returns the item under [touch], or -1.
     *
     * [progress] is how far the lens is shown, from 0 (none) to 1 (full), measured by how far it visibly moves
     * icons rather than by raw strength, so an animation of it looks the same as one of the lens's position. The
     * scale grows in proportion to it already; the distortion is converted by [LensCalculator.distortionForProgress].
     */
    fun compute(
        count: Int,
        size: IntSize,
        insets: LensInsets,
        iconSizePx: Float,
        touch: Offset?,
        progress: Float,
        style: LensStyle,
    ): Int {
        // At rest keep the layout's own no-lens path; otherwise apply progress through the config at full strength.
        // A bubble moves icons in proportion to its magnification beyond 1, so progress scales that directly. Its
        // radius is in the icons' own scale, so a grid drawn smaller than icons are keeps the bubble in proportion.
        val shown = progress > 0f
        val bubbleRadiusPx = style.bubbleRadius.value * iconSizePx / style.iconSize.value
        val config = if (shown) {
            LensConfig(
                iconSizePx,
                LensCalculator.distortionForProgress(progress, style.distortionFactor),
                LensConfig.MIN_SCALE_FACTOR + (style.scaleFactor - LensConfig.MIN_SCALE_FACTOR) * progress,
                style.lensType,
                bubbleRadiusPx,
                1f + (style.bubbleMagnification - 1f) * progress,
            )
        } else {
            LensConfig(
                iconSizePx,
                style.distortionFactor,
                style.scaleFactor,
                style.lensType,
                bubbleRadiusPx,
                style.bubbleMagnification,
            )
        }
        return layout.compute(
            grid = grid(count, size, insets, iconSizePx),
            viewWidth = size.width.toFloat(),
            viewHeight = size.height.toFloat(),
            insetLeft = insets.left,
            insetTop = insets.top,
            touchX = touch?.x ?: NO_TOUCH,
            touchY = touch?.y ?: NO_TOUCH,
            multiplier = if (shown) 1f else 0f,
            config = config,
        )
    }

    val itemCount: Int get() = layout.itemCount

    fun rect(index: Int): Rect {
        val r = layout.rects
        val o = index * 4
        return Rect(r[o], r[o + 1], r[o + 2], r[o + 3])
    }

    /** Raw buffer for allocation-free drawing; see [LensLayout.rects]. */
    val rects: FloatArray get() = layout.rects

    private companion object {
        const val NO_TOUCH = -Float.MAX_VALUE
    }
}

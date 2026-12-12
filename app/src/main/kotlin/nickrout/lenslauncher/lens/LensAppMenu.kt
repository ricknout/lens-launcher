package nickrout.lenslauncher.lens

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import nickrout.lenslauncher.settings.components.GridUnit
import nickrout.lenslauncher.settings.components.IconSize
import nickrout.lenslauncher.settings.components.Symbol

/** One item of an app's menu as the lens shows it: a shortcut with its own [icon], or an action with a [symbol]. */
class LensMenuEntry(
    val label: String,
    val icon: Bitmap? = null,
    @param:DrawableRes val symbol: Int = 0,
    val run: () -> Unit,
)

/**
 * The app menu held open over the lens. The finger that opened it never lifts, so it isn't tapped: the lens tracks
 * the finger, highlights the item under it ([hovered]) and runs that item on release. Each item reports where it is
 * through [onItemPositioned], for that hit test.
 */
@Composable
internal fun LensAppMenu(
    entries: List<LensMenuEntry>,
    hovered: Int,
    onItemPositioned: (Int, LayoutCoordinates) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(GridUnit * 3),
        color = colors.background,
        contentColor = colors.primary,
        shadowElevation = 3.dp,
        modifier = modifier,
    ) {
        Column(Modifier.width(IntrinsicSize.Max).widthIn(min = MinWidth).padding(GridUnit)) {
            entries.forEachIndexed { index, entry ->
                val selected = index == hovered
                // Hovered is shown as selected is in settings: a solid primary pill with the background on top.
                val content = if (selected) colors.background else colors.primary
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(GridUnit * 1.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(GridUnit * 6)
                        .then(if (selected) Modifier.background(colors.primary, CircleShape) else Modifier)
                        .padding(horizontal = GridUnit * 2)
                        .onGloballyPositioned { onItemPositioned(index, it) },
                ) {
                    val icon = entry.icon
                    if (icon != null) {
                        Image(remember(icon) { icon.asImageBitmap() }, null, Modifier.size(IconSize))
                    } else {
                        Symbol(entry.symbol, contentDescription = null, tint = content)
                    }
                    Text(entry.label, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/**
 * Places [content] (the menu) centered above [anchor], the held app's magnified icon, or below it when there isn't
 * room above, and always inside [insets].
 */
@Composable
internal fun AboveAnchor(anchor: Rect, insets: LensInsets, content: @Composable () -> Unit) {
    Layout(content) { measurables, constraints ->
        val margin = GridUnit.roundToPx()
        val gap = GridUnit.roundToPx() * 2
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val maxWidth = (width - insets.left - insets.right - 2 * margin).roundToInt().coerceAtLeast(0)
        val placeable = measurables.single().measure(Constraints(maxWidth = maxWidth))
        val minLeft = insets.left + margin
        val maxLeft = (width - insets.right - margin - placeable.width).coerceAtLeast(minLeft)
        val left = (anchor.center.x - placeable.width / 2f).coerceIn(minLeft, maxLeft)
        val above = anchor.top - gap - placeable.height
        val top = if (above >= insets.top + margin) {
            above
        } else {
            (anchor.bottom + gap).coerceAtMost(height - insets.bottom - margin - placeable.height)
        }
        layout(width, height) { placeable.place(left.roundToInt(), top.roundToInt()) }
    }
}

private val MinWidth = GridUnit * 25

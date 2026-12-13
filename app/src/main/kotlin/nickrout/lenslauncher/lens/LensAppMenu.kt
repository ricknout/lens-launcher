package nickrout.lenslauncher.lens

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import nickrout.lenslauncher.settings.components.GridUnit
import nickrout.lenslauncher.settings.components.IconSize
import nickrout.lenslauncher.settings.components.MenuShape
import nickrout.lenslauncher.settings.components.StrokeWidth
import nickrout.lenslauncher.settings.components.Symbol

/**
 * One item of an app's menu as the lens shows it: a [shortcut] with its own [icon], or an action with a [symbol].
 * Shortcuts come first, and a divider separates them from the actions, as in the Apps screen's menu.
 */
class LensMenuEntry(
    val label: String,
    val icon: Bitmap? = null,
    @param:DrawableRes val symbol: Int = 0,
    val shortcut: Boolean = false,
    val run: () -> Unit,
)

/** What an open menu shows, kept as it was while the menu animates away. */
private class ShownMenu {
    var entries: List<LensMenuEntry> = emptyList()
    var anchor: Rect = Rect.Zero
    var hovered: Int = -1
}

/**
 * The lens's app menu while [open], placed by [AboveAnchor], with the Apps screen menu's motion: it grows from the
 * held icon and fades in, and shrinks back and fades out once closed, still showing what it last did.
 */
@Composable
internal fun AnimatedLensAppMenu(
    open: Boolean,
    entries: List<LensMenuEntry>,
    anchor: Rect,
    hovered: Int,
    insets: LensInsets,
    onItemPositioned: (Int, LayoutCoordinates) -> Unit,
) {
    val expanded = remember { MutableTransitionState(false) }
    expanded.targetState = open
    if (!expanded.currentState && !expanded.targetState) return
    val shown = remember { ShownMenu() }
    if (open) {
        shown.entries = entries
        shown.anchor = anchor
        shown.hovered = hovered
    }
    // Read here rather than inside the content below, since the holder isn't snapshot state: the content then
    // takes them as values, and recomposes whenever they change.
    val shownEntries = shown.entries
    val shownHovered = shown.hovered
    // The same motion as Material's DropdownMenu.
    val motion = MaterialTheme.motionScheme
    val transition = rememberTransition(expanded, label = "LensAppMenu")
    val scale by transition.animateFloat({ motion.fastSpatialSpec() }) { if (it) 1f else CLOSED_SCALE }
    val alpha by transition.animateFloat({ motion.fastEffectsSpec() }) { if (it) 1f else 0f }
    AboveAnchor(shown.anchor, insets, layer = {
        scaleX = scale
        scaleY = scale
        this.alpha = alpha
    }) {
        LensAppMenu(shownEntries, shownHovered, onItemPositioned)
    }
}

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
        shape = MenuShape,
        color = colors.background,
        contentColor = colors.primary,
        shadowElevation = 3.dp,
        // Outlined like every app menu, though over the wallpaper it would stand out without.
        border = BorderStroke(StrokeWidth, colors.secondary),
        modifier = modifier,
    ) {
        Column(Modifier.width(IntrinsicSize.Max).widthIn(min = MinWidth).padding(GridUnit)) {
            entries.forEachIndexed { index, entry ->
                if (index > 0 && entries[index - 1].shortcut && !entry.shortcut) {
                    HorizontalDivider(
                        thickness = StrokeWidth,
                        color = colors.secondary,
                        modifier = Modifier.padding(horizontal = GridUnit * 2, vertical = GridUnit),
                    )
                }
                // Hovered is shown as selected is in settings: a solid primary pill with the background on top. It
                // fades from the item the finger left to the one it's on, as the home page pills do.
                val shown by animateFloatAsState(
                    if (index == hovered) 1f else 0f,
                    MaterialTheme.motionScheme.defaultEffectsSpec(),
                    label = "hovered",
                )
                val content = lerp(colors.primary, colors.background, shown)
                val pill = colors.primary
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(GridUnit * 1.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(GridUnit * 6)
                        .drawBehind {
                            drawRoundRect(pill.copy(alpha = shown), cornerRadius = CornerRadius(size.height / 2))
                        }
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
 * room above, and always inside [insets]. It's drawn in [layer], which scales from the side facing the anchor.
 */
@Composable
internal fun AboveAnchor(
    anchor: Rect,
    insets: LensInsets,
    layer: GraphicsLayerScope.() -> Unit = {},
    content: @Composable () -> Unit,
) {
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
        // As DropdownMenu does: the pivot is the middle of the anchor's span on the menu's facing edge.
        val spanStart = max(anchor.left, left)
        val spanEnd = min(anchor.right, left + placeable.width)
        val pivotX = if (placeable.width == 0) 0.5f else ((spanStart + spanEnd) / 2f - left) / placeable.width
        val origin = TransformOrigin(pivotX.coerceIn(0f, 1f), if (top < anchor.top) 1f else 0f)
        layout(width, height) {
            placeable.placeWithLayer(left.roundToInt(), top.roundToInt()) {
                layer()
                transformOrigin = origin
            }
        }
    }
}

private val MinWidth = GridUnit * 25

/** Material's DropdownMenu scale when closed. */
private const val CLOSED_SCALE = 0.8f

/**
 * The app menu for screen readers, which can't hold on the lens: the same [entries] as an ordinary menu of buttons,
 * opened from an app's long-press action. Running an entry closes it.
 */
@Composable
internal fun LensAppMenuDropdown(
    entries: List<LensMenuEntry>,
    expanded: Boolean,
    onDismiss: () -> Unit,
    offset: DpOffset = DpOffset.Zero,
) {
    val colors = MaterialTheme.colorScheme
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        offset = offset,
        shape = MenuShape,
        containerColor = colors.background,
        // Outlined, so it stands apart from a page of the same color, where its shadow barely shows in the dark.
        border = BorderStroke(StrokeWidth, colors.secondary),
    ) {
        entries.forEachIndexed { index, entry ->
            if (index > 0 && entries[index - 1].shortcut && !entry.shortcut) {
                HorizontalDivider(
                    thickness = StrokeWidth,
                    color = colors.secondary,
                    modifier = Modifier.padding(horizontal = GridUnit * 2, vertical = GridUnit),
                )
            }
            DropdownMenuItem(
                text = { Text(entry.label, color = colors.primary) },
                leadingIcon = {
                    val icon = entry.icon
                    if (icon != null) {
                        Image(remember(icon) { icon.asImageBitmap() }, null, Modifier.size(IconSize))
                    } else {
                        Symbol(entry.symbol, contentDescription = null, tint = colors.primary)
                    }
                },
                onClick = {
                    onDismiss()
                    entry.run()
                },
            )
        }
    }
}

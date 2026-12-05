package nickrout.lenslauncher.settings.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.min
import kotlinx.coroutines.flow.first
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.apps.IconRenderer
import nickrout.lenslauncher.data.settings.IconShape

private val OPTION_SIZE = 64.dp
private val OPTION_SPACING = 8.dp

/** [IconShape] as a Compose [Shape], centred in the largest square that fits. */
fun IconShape.toComposeShape(): Shape = GenericShape { size, _ ->
    val side = min(size.width, size.height)
    val offset = Offset((size.width - side) / 2, (size.height - side) / 2)
    addPath(IconRenderer.shapePath(this@toComposeShape, side).asComposePath(), offset)
}

/** The user-facing name of an [IconShape], matching Pixel Launcher's picker. */
@Composable
fun IconShape.label(): String = stringResource(
    when (this) {
        IconShape.ARCH -> R.string.icon_shape_arch
        IconShape.FOUR_SIDED_COOKIE -> R.string.icon_shape_four_sided_cookie
        IconShape.SEVEN_SIDED_COOKIE -> R.string.icon_shape_seven_sided_cookie
        IconShape.SUNNY -> R.string.icon_shape_sunny
        IconShape.CIRCLE -> R.string.icon_shape_circle
        IconShape.SQUARE -> R.string.icon_shape_square
    },
)

/** A settings row with a horizontal row of shape tiles, styled after the Wallpaper & style shape picker. */
@Composable
fun IconShapeItem(
    title: String,
    selected: IconShape,
    onSelect: (IconShape) -> Unit,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
) {
    SegmentedListItem(
        shapes = settingsItemShapes(index, count),
        colors = settingsItemColors(),
        modifier = modifier.fillMaxWidth(),
        supportingContent = {
            val scroll = rememberScrollState()
            val density = LocalDensity.current
            // Start with the selected shape in view; it may be off the end of the row on narrow screens.
            LaunchedEffect(Unit) {
                snapshotFlow { scroll.viewportSize }.first { it > 0 }
                val end =
                    with(density) { ((OPTION_SIZE + OPTION_SPACING) * selected.ordinal + OPTION_SIZE).roundToPx() }
                scroll.scrollTo((end - scroll.viewportSize).coerceAtLeast(0))
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(OPTION_SPACING),
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .horizontalScroll(scroll)
                    .selectableGroup(),
            ) {
                IconShape.entries.forEach { shape ->
                    IconShapeOption(shape = shape, selected = shape == selected, onClick = { onSelect(shape) })
                }
            }
        },
        content = { Text(title) },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun IconShapeOption(shape: IconShape, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val tileShape = RoundedCornerShape(20.dp)
    // Wallpaper & style uses surfaceContainerHigh tiles in light theme and surfaceBright in dark.
    val tileColor = if (colors.surface.luminance() > 0.5f) colors.surfaceContainerHigh else colors.surfaceBright
    // On selection the border fades in and the tile shrinks inside it, with a little bounce.
    val contentScale by animateFloatAsState(if (selected) 0.86f else 1f, motion.fastSpatialSpec(), label = "scale")
    val borderAlpha by animateFloatAsState(if (selected) 1f else 0f, motion.fastEffectsSpec(), label = "border")
    // The chosen shape takes the primary colour, so the selection reads at a glance.
    val shapeColor by animateColorAsState(
        if (selected) colors.primary else colors.onSurfaceVariant,
        motion.fastEffectsSpec(),
        label = "shape",
    )
    val label = shape.label()
    val composeShape = remember(shape) { shape.toComposeShape() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(OPTION_SIZE)
            .clip(tileShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label },
    ) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer { alpha = borderAlpha }
                .border(2.dp, colors.secondary, tileShape),
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    scaleX = contentScale
                    scaleY = contentScale
                }
                .background(tileColor, tileShape),
        ) {
            Box(Modifier.size(40.dp).background(shapeColor, composeShape))
        }
    }
}

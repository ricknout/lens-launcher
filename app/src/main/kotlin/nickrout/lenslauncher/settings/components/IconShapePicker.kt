package nickrout.lenslauncher.settings.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.graphicsLayer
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
private val SHAPE_SIZE = 48.dp

/** [IconShape] as a Compose [Shape], centered in the largest square that fits. */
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

/**
 * A row of the shapes themselves, without tiles: the chosen one filled with primary at full size, the others with
 * secondary, slightly smaller.
 */
@Composable
fun IconShapeItem(title: String, selected: IconShape, onSelect: (IconShape) -> Unit, modifier: Modifier = Modifier) {
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    // Start with the selected shape in view; it may be off the end of the row on narrow screens.
    LaunchedEffect(Unit) {
        snapshotFlow { scroll.viewportSize }.first { it > 0 }
        val end = with(density) { (PageMargin + OPTION_SIZE * (selected.ordinal + 1)).roundToPx() }
        scroll.scrollTo((end - scroll.viewportSize).coerceAtLeast(0))
    }
    Column(modifier.fillMaxWidth().padding(vertical = GridUnit * 2)) {
        Text(
            title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = PageMargin),
        )
        Row(
            modifier = Modifier
                .padding(top = GridUnit)
                .horizontalScroll(scroll)
                // Inside the scroll, so shapes scroll to the screen edge but rest on the margins.
                .padding(horizontal = PageMargin - (OPTION_SIZE - SHAPE_SIZE) / 2)
                .selectableGroup(),
        ) {
            IconShape.entries.forEach { shape ->
                IconShapeOption(shape = shape, selected = shape == selected, onClick = { onSelect(shape) })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun IconShapeOption(shape: IconShape, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val scale by animateFloatAsState(if (selected) 1f else 0.75f, motion.fastSpatialSpec(), label = "scale")
    val color by animateColorAsState(
        if (selected) colors.primary else colors.secondary,
        motion.fastEffectsSpec(),
        label = "color",
    )
    val label = shape.label()
    val composeShape = remember(shape) { shape.toComposeShape() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(OPTION_SIZE)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                interactionSource = null,
                indication = ripple(bounded = false, radius = OPTION_SIZE / 2),
                onClick = onClick,
            )
            .semantics { contentDescription = label },
    ) {
        Box(
            Modifier
                .size(SHAPE_SIZE)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .background(color, composeShape),
        )
    }
}

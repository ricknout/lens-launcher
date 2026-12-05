@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package nickrout.lenslauncher.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.settings.IconShape
import nickrout.lenslauncher.settings.components.NavigationItem
import nickrout.lenslauncher.settings.components.SettingsScaffold
import nickrout.lenslauncher.settings.components.ShapeBadge
import nickrout.lenslauncher.settings.components.toComposeShape

@Composable
fun SettingsHomeScreen(
    isDefaultHome: Boolean,
    onSetDefaultHome: () -> Unit,
    onShowApps: () -> Unit,
    onNavigate: (Any) -> Unit,
    iconShape: IconShape = IconShape.CIRCLE,
) {
    val colors = MaterialTheme.colorScheme
    val categories = listOf(
        Category(
            LensRoute,
            R.string.category_lens,
            R.string.category_lens_summary,
            icon = null,
            shape = remember(iconShape) { iconShape.toComposeShape() },
            container = colors.primary,
            content = colors.onPrimary,
        ),
        Category(
            AppsRoute,
            R.string.category_apps,
            R.string.category_apps_summary,
            Icons.Rounded.Apps,
            MaterialShapes.Clover4Leaf.toShape(),
            colors.tertiaryContainer,
            colors.onTertiaryContainer,
        ),
        Category(
            AppearanceRoute,
            R.string.category_appearance,
            R.string.category_appearance_summary,
            Icons.Rounded.Palette,
            MaterialShapes.Cookie9Sided.toShape(),
            colors.primaryContainer,
            colors.onPrimaryContainer,
        ),
        Category(
            FeedbackRoute,
            R.string.category_feedback,
            R.string.category_feedback_summary,
            Icons.Rounded.Vibration,
            MaterialShapes.SoftBurst.toShape(),
            colors.secondaryContainer,
            colors.onSecondaryContainer,
        ),
        Category(
            AboutRoute,
            R.string.category_about,
            R.string.category_about_summary,
            Icons.Rounded.Info,
            MaterialShapes.Cookie6Sided.toShape(),
            colors.tertiaryContainer,
            colors.onTertiaryContainer,
        ),
    )
    SettingsScaffold(
        title = stringResource(R.string.settings_title),
        onBack = null,
        actions = {
            IconButton(onClick = onShowApps) {
                Icon(Icons.Rounded.Apps, contentDescription = stringResource(R.string.show_apps))
            }
        },
    ) {
        if (!isDefaultHome) {
            item(key = "default-home") {
                DefaultHomeBanner(onSetDefaultHome, iconShape)
            }
        }
        categories.forEachIndexed { index, category ->
            item(key = category.title) {
                NavigationItem(
                    title = stringResource(category.title),
                    summary = stringResource(category.summary),
                    leading = {
                        ShapeBadge(category.shape, category.container, category.content) {
                            if (category.icon != null) Icon(category.icon, contentDescription = null) else LensGlyph()
                        }
                    },
                    index = index,
                    count = categories.size,
                    onClick = { onNavigate(category.route) },
                )
            }
        }
    }
}

/**
 * A category row. Each gets its own Expressive shape and tonal colour; the lens category's badge is drawn in
 * the chosen icon shape, filled with the primary colour.
 */
private data class Category(
    val route: Any,
    val title: Int,
    val summary: Int,
    val icon: ImageVector?,
    val shape: Shape,
    val container: Color,
    val content: Color,
)

/** Invites making Lens Launcher the home app, with a large, softly rotated shape for some character. */
@Composable
private fun DefaultHomeBanner(onSetDefaultHome: () -> Unit, iconShape: IconShape) {
    val colors = MaterialTheme.colorScheme
    Card(
        colors = CardDefaults.cardColors(
            containerColor = colors.tertiaryContainer,
            contentColor = colors.onTertiaryContainer,
        ),
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
    ) {
        Box {
            val decoration = remember(iconShape) { iconShape.toComposeShape() }
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 36.dp, y = (-28).dp)
                    .size(140.dp)
                    .rotate(-12f)
                    .background(colors.tertiary.copy(alpha = 0.14f), decoration),
            )
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.set_default_title),
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    modifier = Modifier.padding(end = 56.dp),
                )
                Text(stringResource(R.string.set_default_body), style = MaterialTheme.typography.bodyMedium)
                Button(
                    onClick = onSetDefaultHome,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.tertiary,
                        contentColor = colors.onTertiary,
                    ),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Text(stringResource(R.string.set_default_action))
                }
            }
        }
    }
}

/** The app icon's motif, a magnified dot grid, as a 24dp glyph in the current content colour. */
@Composable
private fun LensGlyph() {
    val color = LocalContentColor.current
    Canvas(Modifier.size(24.dp)) {
        val step = 5.dp.toPx()
        val big = 2.6.dp.toPx()
        val medium = 1.7.dp.toPx()
        val small = 1.1.dp.toPx()
        drawCircle(color, big, center)
        for (x in -1..1) {
            for (y in -1..1) {
                if (x != 0 || y != 0) drawCircle(color, medium, center + Offset(x * step, y * step))
            }
        }
        listOf(Offset(2f, 0f), Offset(-2f, 0f), Offset(0f, 2f), Offset(0f, -2f)).forEach {
            drawCircle(color, small, center + it * step)
        }
    }
}

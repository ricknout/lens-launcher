@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package nickrout.lenslauncher.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nickrout.lenslauncher.R
import nickrout.lenslauncher.settings.components.NavigationItem
import nickrout.lenslauncher.settings.components.SettingsScaffold
import nickrout.lenslauncher.settings.components.ShapeBadge

@Composable
fun SettingsHomeScreen(
    isDefaultHome: Boolean,
    onSetDefaultHome: () -> Unit,
    onShowApps: () -> Unit,
    onNavigate: (Any) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val categories = listOf(
        Category(
            LensRoute,
            R.string.category_lens,
            R.string.category_lens_summary,
            icon = null,
        ),
        Category(
            AppsRoute,
            R.string.category_apps,
            R.string.category_apps_summary,
            Icons.Rounded.Apps,
        ),
        Category(
            AppearanceRoute,
            R.string.category_appearance,
            R.string.category_appearance_summary,
            Icons.Rounded.Palette,
        ),
        Category(
            FeedbackRoute,
            R.string.category_feedback,
            R.string.category_feedback_summary,
            Icons.Rounded.Vibration,
        ),
        Category(
            AboutRoute,
            R.string.category_about,
            R.string.category_about_summary,
            Icons.Rounded.Info,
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
                DefaultHomeBanner(onSetDefaultHome)
            }
        }
        categories.forEachIndexed { index, category ->
            item(key = category.title) {
                NavigationItem(
                    title = stringResource(category.title),
                    summary = stringResource(category.summary),
                    leading = {
                        ShapeBadge(CircleShape, colors.primaryContainer, colors.onPrimaryContainer) {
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
 * A category row. Every category's icon sits on the same tonal circle.
 */
private data class Category(val route: Any, val title: Int, val summary: Int, val icon: ImageVector?)

/** Invites making Lens Launcher the home app, with a large, softly rotated app icon for some character. */
@Composable
private fun DefaultHomeBanner(onSetDefaultHome: () -> Unit) {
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
            AppIconSilhouette(
                circleColor = colors.tertiary.copy(alpha = 0.14f),
                dotColor = colors.tertiaryContainer,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 36.dp, y = (-28).dp)
                    .size(140.dp)
                    .rotate(-12f),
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

/**
 * The Lens Launcher logo, from the launcher icon's foreground, as a glyph in the current content colour. The
 * logo spans 45 of the drawable's 108 units, so it's drawn at 48dp for the logo to fill the 20dp a Material
 * icon's artwork does.
 */
@Composable
private fun LensGlyph() {
    Icon(
        painterResource(R.drawable.ic_launcher_foreground),
        contentDescription = null,
        modifier = Modifier.requiredSize(48.dp),
    )
}

/**
 * The app icon in two tones: a [circleColor] disc with the logo's dots in [dotColor], like the real icon's
 * white dots on a dark circle. An adaptive icon's visible circle is 72 of its 108 units, so the foreground is
 * drawn at 1.5 times the circle's size, centred, for the logo to sit in the circle as it does in the icon.
 */
@Composable
private fun AppIconSilhouette(circleColor: Color, dotColor: Color, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.background(circleColor, CircleShape), contentAlignment = Alignment.Center) {
        Icon(
            painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            tint = dotColor,
            modifier = Modifier.requiredSize(maxWidth * 1.5f),
        )
    }
}

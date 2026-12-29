package nickrout.lenslauncher.home

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nickrout.lenslauncher.R
import nickrout.lenslauncher.settings.components.GridUnit
import nickrout.lenslauncher.settings.components.IconSize
import nickrout.lenslauncher.settings.components.Symbol
import nickrout.lenslauncher.widgets.LocalWallpaperContent
import nickrout.lenslauncher.widgets.OnWallpaper
import nickrout.lenslauncher.widgets.OnWallpaperFill

/** Home's pages, in order. */
enum class HomePage(@StringRes val label: Int, @DrawableRes val icon: Int) {
    // The apps symbol, as Settings uses to open the lens.
    LENS(R.string.home_page_lens, R.drawable.ic_apps),
    WIDGETS(R.string.home_page_widgets, R.drawable.ic_widgets),
}

/** The indicator's height, which the lens leaves free at the bottom. */
val HomeIndicatorHeight = GridUnit * 7

/**
 * Chooses a home page. The other pages' symbols, and the buttons, sit on the wallpaper in the settings palette's
 * light or dark, whichever reads on it. Where the wallpaper or background color is as light or dark as Lens
 * Launcher's theme, the current page's symbol sits in a pill of the settings page's background, in primary; elsewhere,
 * and on a background of the theme's own color ([invertPill]), the pill takes the other symbols' color. The pill
 * fades between pages. Pages change only from here, so the lens and widgets keep every drag. With [pages] false
 * there's only the lens, and no choice to show. [onGoogle] adds a Google button before them, since Google sits to the
 * lens's left, showing the Google app's own G, or its [googleIcon] where it has none. [onSearch] adds a search button after them, and [onSettings] a
 * settings button last, so Settings is a tap away without finding Lens Launcher on the lens.
 */
@Composable
fun HomeIndicator(
    current: HomePage,
    onSelect: (HomePage) -> Unit,
    modifier: Modifier = Modifier,
    pages: Boolean = true,
    onGoogle: (() -> Unit)? = null,
    googleIcon: Bitmap? = null,
    onSearch: (() -> Unit)? = null,
    onSettings: (() -> Unit)? = null,
    invertPill: Boolean = false,
) {
    Row(
        modifier.height(HomeIndicatorHeight),
        horizontalArrangement = Arrangement.spacedBy(GridUnit),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onGoogle != null) GoogleButton(googleIcon, onGoogle)
        if (pages) PageTabs(current, onSelect, invertPill)
        if (onSearch != null) IndicatorButton(R.drawable.ic_search, stringResource(R.string.search_apps), onSearch)
        if (onSettings != null) IndicatorButton(R.drawable.ic_settings, stringResource(R.string.settings), onSettings)
    }
}

/**
 * The Google button: the Google app's G, from its icon's monochrome layer, tinted as the other symbols are. Lens
 * Launcher doesn't bundle Google's logo. Where the icon has no such layer (before Android 13), it shows [icon], the
 * app's icon as the lens draws it, in its own colors.
 */
@Composable
private fun GoogleButton(icon: Bitmap?, onClick: () -> Unit) {
    val context = LocalContext.current
    val sizePx = with(LocalDensity.current) { IconSize.roundToPx() }
    // Rendered again when the app's icon changes, as it does when the Google app updates.
    val glyph by produceState<ImageBitmap?>(null, icon, sizePx) {
        value = withContext(Dispatchers.Default) { GoogleApp.glyph(context, sizePx)?.asImageBitmap() }
    }
    IndicatorButton(stringResource(R.string.home_google), onClick) {
        val g = glyph
        when {
            g != null -> Icon(BitmapPainter(g), contentDescription = null, Modifier.size(IconSize), tint = OnWallpaper)

            // As large as a symbol's glyph, which leaves a margin within its box, so it doesn't look larger.
            icon != null -> Image(icon.asImageBitmap(), contentDescription = null, Modifier.size(GridUnit * 2.5f))
        }
    }
}

/** An action beside the page tabs, the size of a tab, its symbol on the wallpaper like a tab that isn't chosen. */
@Composable
private fun IndicatorButton(@DrawableRes icon: Int, label: String, onClick: () -> Unit) {
    IndicatorButton(label, onClick) { Symbol(icon, contentDescription = null, tint = OnWallpaper) }
}

/** An action beside the page tabs, the size of a tab, showing [content] like a tab that isn't chosen. */
@Composable
private fun IndicatorButton(label: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    Box(
        Modifier
            .size(width = GridUnit * 8, height = GridUnit * 6)
            .clickable(interactions, indication = null, onClickLabel = label, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        val colors = MaterialTheme.colorScheme
        Box(
            Modifier.pill().indication(interactions, ripple(color = OnWallpaper)),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

/**
 * The pill inside a tab or button, where its ripple shows: the whole tab or button takes touches, a larger target
 * than the pill, but the ripple stays within the pill's shape.
 */
private fun Modifier.pill(): Modifier = size(width = GridUnit * 7, height = GridUnit * 4).clip(CircleShape)

@Composable
private fun PageTabs(current: HomePage, onSelect: (HomePage) -> Unit, invertPill: Boolean) {
    val colors = MaterialTheme.colorScheme
    // The pill is a piece of the settings page where the background is as light or dark as the theme. Elsewhere, and
    // on a background of the theme's own color, where such a pill would vanish, it's filled as the other symbols are
    // drawn, in the light or dark that reads on the background, so they match, with the color beneath it on top.
    val themeDark = colors.background.luminance() < HALF_LUMINANCE
    val backgroundDark = !LocalWallpaperContent.current.darkContent
    val settingsPill = !invertPill && themeDark == backgroundDark
    val pillFill = if (settingsPill) colors.background else OnWallpaper
    val pillSymbol = if (settingsPill) colors.primary else OnWallpaperFill
    Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(GridUnit)) {
        HomePage.entries.forEach { page ->
            val selected = page == current
            val label = stringResource(page.label)
            val interactions = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .size(width = GridUnit * 8, height = GridUnit * 6)
                    .selectable(selected, interactions, indication = null, role = Role.Tab, onClick = {
                        onSelect(page)
                    })
                    .semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) {
                // The pill fades from the page left to the page chosen.
                val shown by animateFloatAsState(
                    if (selected) 1f else 0f,
                    MaterialTheme.motionScheme.defaultEffectsSpec(),
                    label = "tab",
                )
                val colors = MaterialTheme.colorScheme
                // The current page's pill is a piece of the settings page: its background, its primary on top.
                // Off the pill, the symbol is in the settings palette's light or dark, whichever reads on the wallpaper.
                val onPill = lerp(OnWallpaper, pillSymbol, shown)
                Box(
                    Modifier
                        .pill()
                        .drawBehind { drawRect(pillFill.copy(alpha = shown)) }
                        .indication(interactions, ripple(color = onPill)),
                    contentAlignment = Alignment.Center,
                ) {
                    Symbol(page.icon, contentDescription = null, tint = onPill)
                }
            }
        }
    }
}

/** Below this luminance, a theme's background is dark. */
private const val HALF_LUMINANCE = 0.5f

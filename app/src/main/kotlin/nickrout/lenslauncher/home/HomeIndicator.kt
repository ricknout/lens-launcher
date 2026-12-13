package nickrout.lenslauncher.home

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import nickrout.lenslauncher.R
import nickrout.lenslauncher.settings.components.GridUnit
import nickrout.lenslauncher.settings.components.Symbol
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
 * Chooses a home page: an icon for each, on the wallpaper, with the current page's in a filled pill that fades
 * between them. Pages change
 * only from here, so the lens and widgets keep every drag. With [pages] false there's only the lens, and no choice
 * to show. [onSearch] adds a search button after them, and [onSettings] a settings button last, so Settings is a tap
 * away without finding Lens Launcher on the lens.
 */
@Composable
fun HomeIndicator(
    current: HomePage,
    onSelect: (HomePage) -> Unit,
    modifier: Modifier = Modifier,
    pages: Boolean = true,
    onSearch: (() -> Unit)? = null,
    onSettings: (() -> Unit)? = null,
) {
    Row(
        modifier.height(HomeIndicatorHeight),
        horizontalArrangement = Arrangement.spacedBy(GridUnit),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (pages) PageTabs(current, onSelect)
        if (onSearch != null) IndicatorButton(R.drawable.ic_search, stringResource(R.string.search_apps), onSearch)
        if (onSettings != null) IndicatorButton(R.drawable.ic_settings, stringResource(R.string.settings), onSettings)
    }
}

/** An action beside the page tabs, the size of a tab, its symbol on the wallpaper. */
@Composable
private fun IndicatorButton(@DrawableRes icon: Int, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(width = GridUnit * 8, height = GridUnit * 6)
            .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Symbol(icon, contentDescription = null, tint = OnWallpaper)
    }
}

@Composable
private fun PageTabs(current: HomePage, onSelect: (HomePage) -> Unit) {
    Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(GridUnit)) {
        HomePage.entries.forEach { page ->
            val selected = page == current
            val label = stringResource(page.label)
            Box(
                Modifier
                    .size(width = GridUnit * 8, height = GridUnit * 6)
                    .selectable(selected, role = Role.Tab, onClick = { onSelect(page) })
                    .semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) {
                // The pill fades from the page left to the page chosen.
                val shown by animateFloatAsState(
                    if (selected) 1f else 0f,
                    MaterialTheme.motionScheme.defaultEffectsSpec(),
                    label = "tab",
                )
                val content = OnWallpaper
                val fill = OnWallpaperFill
                Box(
                    Modifier
                        .size(width = GridUnit * 7, height = GridUnit * 4)
                        .drawBehind {
                            drawRoundRect(content.copy(alpha = shown), cornerRadius = CornerRadius(size.height / 2))
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Symbol(page.icon, contentDescription = null, tint = lerp(content, fill, shown))
                }
            }
        }
    }
}

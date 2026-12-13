package nickrout.lenslauncher.home

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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

/** Home's pages, in order. */
enum class HomePage(@StringRes val label: Int, @DrawableRes val icon: Int) {
    // The apps symbol, as Settings uses to open the lens.
    LENS(R.string.home_page_lens, R.drawable.ic_apps),
    WIDGETS(R.string.home_page_widgets, R.drawable.ic_widgets),
}

/** The indicator's height, which the lens leaves free at the bottom. */
val HomeIndicatorHeight = GridUnit * 7

/**
 * Chooses a home page: a pill for each, in the settings palette rather than colors picked for the wallpaper, so it
 * matches Lens Launcher's light or dark theme on any wallpaper. The current page's pill is filled with the settings
 * page's background, its symbol in primary, and the others with secondary, the background color on top. The fill
 * fades between them.
 * Pages change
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

/** An action beside the page tabs, the size of a tab, filled like a tab that isn't chosen. */
@Composable
private fun IndicatorButton(@DrawableRes icon: Int, label: String, onClick: () -> Unit) {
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
            Modifier
                .pill()
                .background(colors.secondary)
                .indication(interactions, ripple(color = colors.background)),
            contentAlignment = Alignment.Center,
        ) {
            Symbol(icon, contentDescription = null, tint = colors.background)
        }
    }
}

/**
 * The pill inside a tab or button, where its ripple shows: the whole tab or button takes touches, a larger target
 * than the pill, but the ripple stays within the pill's shape.
 */
private fun Modifier.pill(): Modifier = size(width = GridUnit * 7, height = GridUnit * 4).clip(CircleShape)

@Composable
private fun PageTabs(current: HomePage, onSelect: (HomePage) -> Unit) {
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
                val fill = lerp(colors.secondary, colors.background, shown)
                val onFill = lerp(colors.background, colors.primary, shown)
                Box(
                    Modifier
                        .pill()
                        .drawBehind { drawRect(fill) }
                        .indication(interactions, ripple(color = onFill)),
                    contentAlignment = Alignment.Center,
                ) {
                    Symbol(page.icon, contentDescription = null, tint = onFill)
                }
            }
        }
    }
}

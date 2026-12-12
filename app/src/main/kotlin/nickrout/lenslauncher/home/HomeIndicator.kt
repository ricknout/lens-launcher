package nickrout.lenslauncher.home

import androidx.annotation.StringRes
import androidx.compose.foundation.background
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
enum class HomePage(@StringRes val label: Int) {
    LENS(R.string.home_page_lens),
    WIDGETS(R.string.home_page_widgets),
}

/** The indicator's height, which the lens leaves free at the bottom. */
val HomeIndicatorHeight = GridUnit * 7

/**
 * Chooses a home page: an icon for each, on the wallpaper, with the current page's in a filled pill. Pages change
 * only from here, so the lens and widgets keep every drag.
 */
@Composable
fun HomeIndicator(current: HomePage, onSelect: (HomePage) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.height(HomeIndicatorHeight).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(GridUnit),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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
                Box(
                    Modifier
                        .size(width = GridUnit * 7, height = GridUnit * 4)
                        .then(if (selected) Modifier.background(OnWallpaper, CircleShape) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    val tint = if (selected) OnWallpaperFill else OnWallpaper
                    when (page) {
                        HomePage.LENS -> LensMark(tint)
                        HomePage.WIDGETS -> Symbol(R.drawable.ic_widgets, contentDescription = null, tint = tint)
                    }
                }
            }
        }
    }
}

/** The Lens Launcher logo, at a symbol's size, as Settings shows it for Lens. */
@Composable
private fun LensMark(tint: Color) {
    // The logo spans 45 of the drawable's 108 units, so 48dp draws it at a symbol's 20dp.
    Icon(
        painterResource(R.drawable.ic_launcher_foreground),
        contentDescription = null,
        tint = tint,
        modifier = Modifier.requiredSize(GridUnit * 6),
    )
}

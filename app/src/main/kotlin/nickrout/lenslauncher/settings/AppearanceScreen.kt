
package nickrout.lenslauncher.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.iconpack.IconPackInfo
import nickrout.lenslauncher.data.settings.BackgroundMode
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.data.settings.ThemeMode
import nickrout.lenslauncher.settings.components.ChoiceItem
import nickrout.lenslauncher.settings.components.ColorPickerDialog
import nickrout.lenslauncher.settings.components.ColorSwatch
import nickrout.lenslauncher.settings.components.IconPackSheet
import nickrout.lenslauncher.settings.components.IconShapeItem
import nickrout.lenslauncher.settings.components.NavigationItem
import nickrout.lenslauncher.settings.components.ResetDefaultsButton
import nickrout.lenslauncher.settings.components.SettingsScaffold
import nickrout.lenslauncher.settings.components.SwitchItem
import nickrout.lenslauncher.settings.components.Symbol

private enum class ColorTarget { BACKGROUND, HIGHLIGHT }

/** Google Play's search for icon packs; Play opens it in its app where installed. */
private const val ICON_PACK_SEARCH_URL = "https://play.google.com/store/search?q=icon%20pack&c=apps"

/**
 * The chosen pack's name, or the system icons when none is chosen or it has been uninstalled. Blank (but still a
 * line, so the row keeps its height) while the packs load.
 */
@Composable
private fun iconPackSummary(selected: String?, packs: List<IconPackInfo>?): String {
    val system = stringResource(R.string.icon_pack_system)
    if (selected == null) return system
    if (packs == null) return " "
    return packs.firstOrNull { it.packageName == selected }?.label ?: system
}

@Composable
fun AppearanceScreen(
    settings: LauncherSettings,
    iconPacks: List<IconPackInfo>?,
    onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
) {
    var colorTarget by remember { mutableStateOf<ColorTarget?>(null) }
    var choosingIconPack by rememberSaveable { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current

    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val wallpaperPicker = remember(context) { WallpaperPicker.intent(context) }
    val themeOptions = listOf(
        ThemeMode.SYSTEM to stringResource(R.string.theme_system),
        ThemeMode.LIGHT to stringResource(R.string.theme_light),
        ThemeMode.DARK to stringResource(R.string.theme_dark),
    )
    val backgroundOptions = listOf(
        BackgroundMode.WALLPAPER to stringResource(R.string.background_wallpaper),
        BackgroundMode.COLOR to stringResource(R.string.background_color),
    )
    val matchTheme = stringResource(R.string.color_match_theme)

    SettingsScaffold(
        title = stringResource(R.string.category_appearance),
        onBack = onBack,
        actions = {
            ResetDefaultsButton(
                stringResource(R.string.reset_appearance_message),
                enabled = settings.withDefaultAppearance() != settings,
                onReset = onReset,
            )
        },
    ) {
        item(key = "theme") {
            ChoiceItem(
                title = stringResource(R.string.setting_theme),
                options = themeOptions,
                selected = settings.themeMode,
                onSelect = { mode -> onUpdate { it.copy(themeMode = mode) } },
            )
        }

        item(key = "icon-shape") {
            IconShapeItem(
                title = stringResource(R.string.setting_icon_shape),
                selected = settings.iconShape,
                onSelect = { shape -> onUpdate { it.copy(iconShape = shape) } },
            )
        }
        item(key = "icon-pack") {
            NavigationItem(
                title = stringResource(R.string.setting_icon_pack),
                summary = iconPackSummary(settings.iconPack, iconPacks),
                onClick = { choosingIconPack = true },
            )
        }
        item(key = "monochrome") {
            SwitchItem(
                title = stringResource(R.string.setting_monochrome_icons),
                summary = stringResource(R.string.setting_monochrome_icons_summary),
                checked = settings.monochromeIcons,
                onCheckedChange = { v -> onUpdate { it.copy(monochromeIcons = v) } },
            )
        }
        item(key = "background") {
            ChoiceItem(
                title = stringResource(R.string.setting_background),
                options = backgroundOptions,
                selected = settings.background,
                onSelect = { mode -> onUpdate { it.copy(background = mode) } },
            )
        }
        item(key = "background-color") {
            NavigationItem(
                title = stringResource(R.string.setting_background_color),
                summary = if (settings.backgroundColor == null) matchTheme else null,
                trailing = { ColorSwatch(settings.backgroundColor?.let(::Color) ?: colors.background) },
                enabled = settings.background == BackgroundMode.COLOR,
                onClick = { colorTarget = ColorTarget.BACKGROUND },
            )
        }
        item(key = "highlight-color") {
            NavigationItem(
                title = stringResource(R.string.setting_highlight_color),
                summary = if (settings.highlightColor == null) matchTheme else null,
                // Matching the theme, home draws it as it draws the widget border: in primary, over a wallpaper that suits.
                trailing = { ColorSwatch(settings.highlightColor?.let(::Color) ?: colors.primary) },
                onClick = { colorTarget = ColorTarget.HIGHLIGHT },
            )
        }
        if (wallpaperPicker != null) {
            item(key = "wallpaper-style") {
                NavigationItem(
                    title = stringResource(R.string.setting_wallpaper_style),
                    summary = stringResource(R.string.setting_wallpaper_style_summary),
                    trailing = { Symbol(R.drawable.ic_open_in_new, contentDescription = null) },
                    onClick = { context.startActivity(wallpaperPicker) },
                )
            }
        }
    }

    if (choosingIconPack) {
        IconPackSheet(
            packs = iconPacks,
            selected = settings.iconPack,
            onSelect = { pack -> onUpdate { it.copy(iconPack = pack) } },
            // With nothing to open the link, the button just does nothing.
            onGetMore = { val _ = runCatching { uriHandler.openUri(ICON_PACK_SEARCH_URL) } },
            onDismiss = { choosingIconPack = false },
        )
    }

    colorTarget?.let { target ->
        ColorPickerDialog(
            title = stringResource(
                if (target ==
                    ColorTarget.BACKGROUND
                ) {
                    R.string.setting_background_color
                } else {
                    R.string.setting_highlight_color
                },
            ),
            initial = if (target == ColorTarget.BACKGROUND) settings.backgroundColor else settings.highlightColor,
            themeColor = if (target == ColorTarget.BACKGROUND) colors.background else colors.primary,
            onConfirm = { color ->
                onUpdate {
                    if (target ==
                        ColorTarget.BACKGROUND
                    ) {
                        it.copy(backgroundColor = color)
                    } else {
                        it.copy(highlightColor = color)
                    }
                }
                colorTarget = null
            },
            onDismiss = { colorTarget = null },
        )
    }
}

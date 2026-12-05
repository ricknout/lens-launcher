@file:OptIn(ExperimentalMaterial3Api::class)

package nickrout.lenslauncher.settings

import android.os.Build
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.iconpack.IconPackInfo
import nickrout.lenslauncher.data.settings.BackgroundMode
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.data.settings.ThemeMode
import nickrout.lenslauncher.settings.components.ChoiceItem
import nickrout.lenslauncher.settings.components.ColorPickerDialog
import nickrout.lenslauncher.settings.components.ColorSwatch
import nickrout.lenslauncher.settings.components.NavigationItem
import nickrout.lenslauncher.settings.components.SettingsScaffold
import nickrout.lenslauncher.settings.components.SwitchItem
import nickrout.lenslauncher.settings.components.groupHeader

private enum class ColorTarget { BACKGROUND, HIGHLIGHT }

@Composable
fun AppearanceScreen(
    settings: LauncherSettings,
    iconPacks: List<IconPackInfo>,
    onLoadIconPacks: () -> Unit,
    onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
) {
    var colorTarget by remember { mutableStateOf<ColorTarget?>(null) }
    var showIconPacks by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { onLoadIconPacks() }

    val colors = MaterialTheme.colorScheme
    val themeHeader = stringResource(R.string.group_theme)
    val homeHeader = stringResource(R.string.group_lens_colors)
    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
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
    val iconPackLabel = settings.iconPackPackage
        ?.let { pkg -> iconPacks.firstOrNull { it.packageName == pkg }?.label ?: pkg }
        ?: stringResource(R.string.icon_pack_default)

    SettingsScaffold(
        title = stringResource(R.string.category_appearance),
        onBack = onBack,
        actions = { TextButton(onClick = onReset) { Text(stringResource(R.string.reset_defaults)) } },
    ) {
        groupHeader(themeHeader)
        val themeCount = if (supportsDynamic) 2 else 1
        item(key = "theme") {
            ChoiceItem(
                title = stringResource(R.string.setting_theme),
                options = themeOptions,
                selected = settings.themeMode,
                onSelect = { mode -> onUpdate { it.copy(themeMode = mode) } },
                index = 0,
                count = themeCount,
            )
        }
        if (supportsDynamic) {
            item(key = "dynamic") {
                SwitchItem(
                    title = stringResource(R.string.setting_dynamic_color),
                    summary = stringResource(R.string.setting_dynamic_color_summary),
                    checked = settings.dynamicColor,
                    onCheckedChange = { v -> onUpdate { it.copy(dynamicColor = v) } },
                    index = 1,
                    count = 2,
                )
            }
        }

        groupHeader(homeHeader)
        item(key = "background") {
            ChoiceItem(
                title = stringResource(R.string.setting_background),
                options = backgroundOptions,
                selected = settings.background,
                onSelect = { mode -> onUpdate { it.copy(background = mode) } },
                index = 0,
                count = 4,
            )
        }
        item(key = "background-color") {
            NavigationItem(
                title = stringResource(R.string.setting_background_color),
                summary = if (settings.backgroundColor == null) matchTheme else null,
                trailing = { ColorSwatch(settings.backgroundColor?.let(::Color) ?: colors.surfaceContainer) },
                enabled = settings.background == BackgroundMode.COLOR,
                onClick = { colorTarget = ColorTarget.BACKGROUND },
                index = 1,
                count = 4,
            )
        }
        item(key = "highlight-color") {
            NavigationItem(
                title = stringResource(R.string.setting_highlight_color),
                summary = if (settings.highlightColor == null) matchTheme else null,
                trailing = { ColorSwatch(settings.highlightColor?.let(::Color) ?: colors.primary) },
                onClick = { colorTarget = ColorTarget.HIGHLIGHT },
                index = 2,
                count = 4,
            )
        }
        item(key = "icon-pack") {
            NavigationItem(
                title = stringResource(R.string.setting_icon_pack),
                summary = iconPackLabel,
                onClick = { showIconPacks = true },
                index = 3,
                count = 4,
            )
        }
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
            themeColor = if (target == ColorTarget.BACKGROUND) colors.surfaceContainer else colors.primary,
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

    if (showIconPacks) {
        ModalBottomSheet(onDismissRequest = { showIconPacks = false }) {
            val options = listOf<IconPackInfo?>(null) + iconPacks
            options.forEach { pack ->
                val selected = settings.iconPackPackage == pack?.packageName
                ListItem(
                    selected = selected,
                    onClick = {
                        onUpdate { it.copy(iconPackPackage = pack?.packageName) }
                        showIconPacks = false
                    },
                    leadingContent = { RadioButton(selected = selected, onClick = null) },
                    modifier = Modifier.semantics { role = Role.RadioButton },
                    content = { Text(pack?.label ?: stringResource(R.string.icon_pack_default)) },
                )
            }
            if (iconPacks.isEmpty()) {
                Text(
                    stringResource(R.string.icon_pack_none_installed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
            }
            androidx.compose.foundation.layout.Spacer(Modifier.navigationBarsPadding().padding(bottom = 16.dp))
        }
    }
}

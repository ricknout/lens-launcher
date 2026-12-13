package nickrout.lenslauncher.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.pro.ProState
import nickrout.lenslauncher.settings.components.GridUnit
import nickrout.lenslauncher.settings.components.NavigationItem
import nickrout.lenslauncher.settings.components.PageMargin
import nickrout.lenslauncher.settings.components.SettingsScaffold
import nickrout.lenslauncher.settings.components.Symbol
import nickrout.lenslauncher.settings.components.SymbolButton
import nickrout.lenslauncher.settings.pro.ProPrompt
import nickrout.lenslauncher.settings.pro.ProUiState

@Composable
fun SettingsHomeScreen(
    isDefaultHome: Boolean,
    onSetDefaultHome: () -> Unit,
    onShowApps: () -> Unit,
    onNavigate: (Any) -> Unit,
    pro: ProUiState? = null,
    onShowPro: () -> Unit = {},
    onSnoozeProPrompt: () -> Unit = {},
) {
    val proCategory = pro?.let {
        val owned = it.state == ProState.PRO
        Category(
            ProRoute,
            R.string.category_pro,
            if (owned) R.string.pro_unlocked else R.string.category_pro_summary,
            R.drawable.ic_workspace_premium,
            checked = owned,
        )
    }
    val categories = listOfNotNull(
        Category(LensRoute, R.string.category_lens, R.string.category_lens_summary, icon = null),
        // Home holds Pro features only so far, so it's listed once Pro is offered.
        pro?.let { Category(HomeRoute, R.string.category_home, R.string.category_home_summary, R.drawable.ic_home) },
        Category(AppsRoute, R.string.category_apps, R.string.category_apps_summary, R.drawable.ic_apps),
        Category(
            AppearanceRoute,
            R.string.category_appearance,
            R.string.category_appearance_summary,
            R.drawable.ic_palette,
        ),
        Category(
            FeedbackRoute,
            R.string.category_feedback,
            R.string.category_feedback_summary,
            R.drawable.ic_vibration,
        ),
        proCategory,
        Category(AboutRoute, R.string.category_about, R.string.category_about_summary, R.drawable.ic_info),
    )
    SettingsScaffold(
        title = stringResource(R.string.settings_title),
        onBack = null,
        actions = { SymbolButton(R.drawable.ic_apps, stringResource(R.string.show_apps), onShowApps) },
    ) {
        if (!isDefaultHome) {
            item(key = "default-home") {
                DefaultHomePrompt(onSetDefaultHome)
            }
        } else if (pro != null && pro.state == ProState.FREE && !pro.promptSnoozed) {
            // Only once Lens Launcher is the home app, so the two prompts never stack.
            item(key = "pro-prompt") {
                ProPrompt(onShowPro = onShowPro, onNotNow = onSnoozeProPrompt)
            }
        }
        categories.forEach { category ->
            item(key = category.title) {
                NavigationItem(
                    title = stringResource(category.title),
                    summary = stringResource(category.summary),
                    leading = {
                        if (category.icon !=
                            null
                        ) {
                            Symbol(category.icon, contentDescription = null)
                        } else {
                            LensGlyph()
                        }
                    },
                    trailing = if (category.checked) {
                        {
                            Symbol(
                                R.drawable.ic_verified,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    } else {
                        null
                    },
                    onClick = { onNavigate(category.route) },
                )
            }
        }
    }
}

/**
 * A category row; [icon] is a Material Symbol drawable, or null for the Lens Launcher logo. [checked] ends the row with
 * a check, as Pro does once it's unlocked.
 */
private data class Category(
    val route: Any,
    val title: Int,
    val summary: Int,
    val icon: Int?,
    val checked: Boolean = false,
)

/** Invites making Lens Launcher the home app: plain text and the page's one filled button. */
@Composable
private fun DefaultHomePrompt(onSetDefaultHome: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        verticalArrangement = Arrangement.spacedBy(GridUnit),
        modifier = Modifier.fillMaxWidth().padding(start = PageMargin, end = PageMargin, bottom = GridUnit * 5),
    ) {
        Text(
            stringResource(R.string.set_default_title),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.primary,
        )
        Text(
            stringResource(R.string.set_default_body),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.secondary,
        )
        Button(
            onClick = onSetDefaultHome,
            modifier = Modifier.padding(top = GridUnit * 2).heightIn(min = GridUnit * 6),
        ) {
            Text(stringResource(R.string.set_default_action))
        }
    }
}

/**
 * The Lens Launcher logo, from the launcher icon's foreground, as a glyph in the current content color. The
 * logo spans 45 of the drawable's 108 units, so it's drawn at 48dp for the logo to fill the 20dp a symbol's
 * artwork does.
 */
@Composable
private fun LensGlyph() {
    Icon(
        painterResource(R.drawable.ic_launcher_foreground),
        contentDescription = null,
        modifier = Modifier.requiredSize(GridUnit * 6),
    )
}

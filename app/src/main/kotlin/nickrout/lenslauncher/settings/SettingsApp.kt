package nickrout.lenslauncher.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay

/**
 * Settings navigation. [settingsViewModel] is the activity-scoped instance that also drives the theme, so
 * every preference screen shares one source of truth.
 */
@Composable
fun SettingsApp(
    settingsViewModel: SettingsViewModel,
    onSetDefaultHome: () -> Unit,
    onShowApps: () -> Unit,
    onExit: () -> Unit,
    startRoute: NavKey = SettingsHomeRoute,
) {
    val backStack = rememberNavBackStack(startRoute)
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
    val isDefaultHome by settingsViewModel.isDefaultHome.collectAsStateWithLifecycle()
    val iconPacks by settingsViewModel.iconPacks.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        settingsViewModel.refreshDefaultHome()
        onPauseOrDispose {}
    }
    val back: () -> Unit = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) else onExit() }

    NavDisplay(
        backStack = backStack,
        onBack = back,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<SettingsHomeRoute> {
                SettingsHomeScreen(
                    isDefaultHome = isDefaultHome,
                    onSetDefaultHome = onSetDefaultHome,
                    onShowApps = onShowApps,
                    onNavigate = { backStack.add(it as NavKey) },
                )
            }
            entry<LensRoute> {
                settings?.let { s ->
                    LensSettingsScreen(s, settingsViewModel::update, settingsViewModel::resetLens, back)
                }
            }
            entry<AppsRoute> {
                val appsViewModel: AppsViewModel = hiltViewModel()
                val state by appsViewModel.uiState.collectAsStateWithLifecycle()
                AppsScreen(
                    state = state,
                    onQueryChange = appsViewModel::setQuery,
                    onVisibleChange = appsViewModel::setVisible,
                    onShowAll = appsViewModel::showAll,
                    onSortTypeChange = appsViewModel::setSortType,
                    onAppInfo = { appsViewModel.openAppInfo(it) },
                    onUninstall = { appsViewModel.uninstall(it) },
                    onBack = back,
                )
            }
            entry<AppearanceRoute> {
                settings?.let { s ->
                    AppearanceScreen(
                        settings = s,
                        iconPacks = iconPacks,
                        onLoadIconPacks = settingsViewModel::loadIconPacks,
                        onUpdate = settingsViewModel::update,
                        onReset = settingsViewModel::resetAppearance,
                        onBack = back,
                    )
                }
            }
            entry<FeedbackRoute> {
                settings?.let { s ->
                    FeedbackScreen(s, settingsViewModel::update, settingsViewModel::resetFeedback, back)
                }
            }
            entry<AboutRoute> {
                AboutScreen(onLicenses = { backStack.add(LicensesRoute) }, onBack = back)
            }
            entry<LicensesRoute> { LicensesScreen(onBack = back) }
        },
    )
}

package nickrout.lenslauncher.settings

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import nickrout.lenslauncher.data.settings.IconShape

private const val CROSSFADE_MS = 700

/** Matches Navigation 3's default push/pop fade, so all three transitions look the same. */
private fun crossfade(): ContentTransform = ContentTransform(fadeIn(tween(CROSSFADE_MS)), fadeOut(tween(CROSSFADE_MS)))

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
        // One crossfade for every navigation. The predictive back default (a fade plus scaling the old screen to
        // 70%) differs from the push and pop fades, so a back gesture would animate differently to a back tap.
        transitionSpec = { crossfade() },
        popTransitionSpec = { crossfade() },
        predictivePopTransitionSpec = { crossfade() },
        entryProvider = entryProvider {
            entry<SettingsHomeRoute> {
                SettingsHomeScreen(
                    isDefaultHome = isDefaultHome,
                    onSetDefaultHome = onSetDefaultHome,
                    onShowApps = onShowApps,
                    onNavigate = { backStack.add(it as NavKey) },
                    iconShape = settings?.iconShape ?: IconShape.CIRCLE,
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

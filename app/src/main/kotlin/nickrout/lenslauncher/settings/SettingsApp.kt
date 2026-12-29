package nickrout.lenslauncher.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.pro.ProState
import nickrout.lenslauncher.data.pro.isPro
import nickrout.lenslauncher.home.LensNotificationListener
import nickrout.lenslauncher.settings.pro.ProFeature
import nickrout.lenslauncher.settings.pro.ProScreen
import nickrout.lenslauncher.settings.pro.ProSheet
import nickrout.lenslauncher.settings.pro.ProViewModel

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
    proViewModel: ProViewModel? = null,
) {
    val backStack = rememberNavBackStack(startRoute)
    // Null when Pro isn't offered (release builds before it's on sale), so nothing mentions it.
    val pro = proViewModel?.takeIf { it.offered }
    val proState = pro?.uiState?.collectAsStateWithLifecycle()?.value
    val activity = LocalActivity.current
    val purchase: () -> Unit = { activity?.let { pro?.purchase(it) } }
    var proSheet by rememberSaveable { mutableStateOf(false) }
    // The locked feature that opened the sheet, which leads its list.
    var proSheetFeature by rememberSaveable { mutableStateOf<ProFeature?>(null) }
    val showPro: (ProFeature?) -> Unit = { feature ->
        proSheetFeature = feature
        proSheet = true
    }
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
    val isDefaultHome by settingsViewModel.isDefaultHome.collectAsStateWithLifecycle()
    val iconPacks by settingsViewModel.iconPacks.collectAsStateWithLifecycle()
    val homeItemCount by settingsViewModel.homeItemCount.collectAsStateWithLifecycle()
    val googleAvailable by settingsViewModel.googleAvailable.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        settingsViewModel.refreshDefaultHome()
        settingsViewModel.refreshIconPacks()
        pro?.refresh()
        onPauseOrDispose {}
    }
    val back: () -> Unit = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) else onExit() }

    // Only the top entry takes touches. During a crossfade the leaving screen is still drawn above the
    // destination, so a tap meant for Show apps (top right on Settings) would otherwise hit the leaving screen's
    // Reset to defaults in the same spot.
    @Composable
    fun Screen(key: NavKey, content: @Composable () -> Unit) = TouchableWhen(backStack.lastOrNull() == key, content)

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
            entry<SettingsHomeRoute> { key ->
                Screen(key) {
                    SettingsHomeScreen(
                        isDefaultHome = isDefaultHome,
                        onSetDefaultHome = onSetDefaultHome,
                        onShowApps = onShowApps,
                        onNavigate = { backStack.add(it as NavKey) },
                        pro = proState,
                        onShowPro = { showPro(null) },
                        onSnoozeProPrompt = { pro?.snoozePrompt() },
                    )
                }
            }
            entry<LensRoute> { key ->
                Screen(key) {
                    settings?.let { s ->
                        LensSettingsScreen(
                            s,
                            settingsViewModel::update,
                            settingsViewModel::resetLens,
                            back,
                            proLocked = proState?.state?.isPro != true,
                            onLocked = showPro,
                            homeItemCount = homeItemCount,
                        )
                    }
                }
            }
            entry<AppsRoute> { key ->
                Screen(key) {
                    val appsViewModel: AppsViewModel = hiltViewModel()
                    val state by appsViewModel.uiState.collectAsStateWithLifecycle()
                    val context = LocalContext.current
                    // An app can go between being listed and being opened; say so rather than doing nothing.
                    val reported = { opened: Boolean ->
                        if (!opened) Toast.makeText(context, R.string.error_app_not_found, Toast.LENGTH_SHORT).show()
                    }
                    AppsScreen(
                        state = state,
                        onQueryChange = appsViewModel::setQuery,
                        onVisibleChange = appsViewModel::setVisible,
                        onShowAll = appsViewModel::showAll,
                        onSortTypeChange = appsViewModel::setSortType,
                        onGroupingChange = appsViewModel::setGrouping,
                        onAppInfo = { reported(appsViewModel.openAppInfo(it)) },
                        onUninstall = { reported(appsViewModel.uninstall(it)) },
                        onBack = back,
                        onOrderChange = appsViewModel::setOrder,
                        onLocked = showPro,
                        loadShortcuts = appsViewModel::shortcuts,
                        onShortcut = { reported(appsViewModel.startShortcut(it)) },
                        onCustomize = appsViewModel::customize,
                        onOpen = { reported(appsViewModel.open(it)) },
                        previewIcon = appsViewModel::previewIcon,
                        onLockChange = appsViewModel::setLocked,
                        onCreateFolder = appsViewModel::createFolder,
                        onRenameFolder = appsViewModel::renameFolder,
                        onDeleteFolder = appsViewModel::deleteFolder,
                        onMoveToFolder = appsViewModel::moveToFolder,
                        onReorder = appsViewModel::reorder,
                    )
                }
            }
            entry<AppearanceRoute> { key ->
                Screen(key) {
                    settings?.let { s ->
                        AppearanceScreen(
                            settings = s,
                            iconPacks = iconPacks,
                            onUpdate = settingsViewModel::update,
                            onReset = settingsViewModel::resetAppearance,
                            onBack = back,
                        )
                    }
                }
            }
            entry<HomeRoute> { key ->
                Screen(key) {
                    settings?.let { s ->
                        HomeSettingsScreen(
                            settings = s,
                            proLocked = proState?.state?.isPro != true,
                            onUpdate = settingsViewModel::update,
                            onLocked = showPro,
                            onBack = back,
                            onReset = settingsViewModel::resetHome,
                            googleAvailable = googleAvailable,
                        )
                    }
                }
            }
            entry<FeedbackRoute> { key ->
                Screen(key) {
                    settings?.let { s ->
                        val context = LocalContext.current
                        var access by remember { mutableStateOf(LensNotificationListener.hasAccess(context)) }
                        // Access is given in Android's settings, so check again whenever Lens Launcher comes back.
                        LifecycleResumeEffect(Unit) {
                            access = LensNotificationListener.hasAccess(context)
                            onPauseOrDispose {}
                        }
                        FeedbackScreen(
                            settings = s,
                            onUpdate = settingsViewModel::update,
                            onReset = settingsViewModel::resetFeedback,
                            onBack = back,
                            proLocked = proState?.state?.isPro != true,
                            onLocked = showPro,
                            notificationAccess = access,
                            onRequestNotificationAccess = {
                                try {
                                    context.startActivity(LensNotificationListener.accessSettings(context))
                                } catch (_: ActivityNotFoundException) {
                                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                }
                            },
                        )
                    }
                }
            }
            entry<AboutRoute> { key ->
                Screen(key) {
                    AboutScreen(
                        onLicenses = { backStack.add(LicensesRoute) },
                        onBack = back,
                        debugPro = pro?.debug?.let { proState?.state == ProState.PRO },
                        onDebugProChange = { pro?.debug?.setPro(it) },
                    )
                }
            }
            entry<ProRoute> { key ->
                Screen(key) {
                    if (pro != null && proState != null) {
                        ProScreen(proState, purchase, pro::restore, back, events = pro.events)
                    }
                }
            }
            entry<LicensesRoute> { key -> Screen(key) { LicensesScreen(onBack = back) } }
        },
    )
    if (proSheet && pro != null && proState != null) {
        ProSheet(
            proState,
            purchase,
            pro::restore,
            onDismiss = { proSheet = false },
            first = proSheetFeature,
            events = pro.events,
        )
    }
}

/** Shows [content], swallowing every touch on it unless [enabled]. */
@Composable
private fun TouchableWhen(enabled: Boolean, content: @Composable () -> Unit) {
    Box {
        content()
        if (!enabled) {
            Box(
                Modifier.matchParentSize().pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                    }
                },
            )
        }
    }
}

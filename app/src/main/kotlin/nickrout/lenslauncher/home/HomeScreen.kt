package nickrout.lenslauncher.home

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.apps.IconChange
import nickrout.lenslauncher.data.launcher.AppShortcut
import nickrout.lenslauncher.lens.LensGrid
import nickrout.lenslauncher.lens.LensInsets
import nickrout.lenslauncher.lens.LensItem
import nickrout.lenslauncher.lens.LensMenuEntry
import nickrout.lenslauncher.lens.toLensStyle
import nickrout.lenslauncher.settings.components.AppCustomizeSheet

/** What the app menu on the lens can do. */
class HomeMenuActions(
    val loadShortcuts: suspend (AppKey) -> List<AppShortcut> = { emptyList() },
    val onShortcut: (AppShortcut) -> Unit = {},
    val onAppInfo: (AppKey) -> Unit = {},
    val onHide: (AppKey) -> Unit = {},
    val onUninstall: (AppKey) -> Unit = {},
    val onCustomize: suspend (AppKey, String?, IconChange) -> Boolean = { _, _, _ -> true },
    val previewIcon: suspend (Uri, Int) -> Bitmap? = { _, _ -> null },
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    onLaunch: (LensItem, Rect) -> Unit,
    modifier: Modifier = Modifier,
    resetKey: Any? = null,
    menu: HomeMenuActions = HomeMenuActions(),
) {
    var customizing by rememberSaveable { mutableStateOf<String?>(null) }
    val appInfo = stringResource(R.string.app_info)
    val customize = stringResource(R.string.customize)
    val hide = stringResource(R.string.hide_from_home)
    val uninstall = stringResource(R.string.uninstall)
    // The same menu as on the Apps screen, less Show (hidden apps aren't on the lens).
    val loadMenu: suspend (LensItem) -> List<LensMenuEntry> = { item ->
        val key = item.key
        menu.loadShortcuts(key).map { shortcut ->
            LensMenuEntry(shortcut.label, shortcut.icon, R.drawable.ic_open_in_new, shortcut = true) {
                menu.onShortcut(shortcut)
            }
        } + listOf(
            LensMenuEntry(appInfo, symbol = R.drawable.ic_info) { menu.onAppInfo(key) },
            LensMenuEntry(customize, symbol = R.drawable.ic_edit) { customizing = key.id },
            LensMenuEntry(hide, symbol = R.drawable.ic_visibility_off) { menu.onHide(key) },
            LensMenuEntry(uninstall, symbol = R.drawable.ic_delete) { menu.onUninstall(key) },
        )
    }
    val style = state.settings.toLensStyle(MaterialTheme.colorScheme)
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val safe = WindowInsets.safeDrawing
    val insets = LensInsets(
        left = safe.getLeft(density, direction).toFloat(),
        top = safe.getTop(density).toFloat(),
        right = safe.getRight(density, direction).toFloat(),
        bottom = safe.getBottom(density).toFloat(),
    )
    Box(modifier.fillMaxSize()) {
        LensGrid(
            items = state.items,
            style = style,
            onLaunch = onLaunch,
            insets = insets,
            resetKey = resetKey,
            holdDelayMs = if (state.appMenu) state.settings.holdDelayMs else null,
            loadMenu = loadMenu,
            modifier = Modifier.fillMaxSize(),
        )
        if (state.loading) {
            val description = stringResource(R.string.loading_apps)
            LoadingIndicator(
                Modifier
                    .align(Alignment.Center)
                    .semantics { contentDescription = description },
            )
        }
    }
    state.entries.values.firstOrNull { it.app.key.id == customizing }?.let { entry ->
        AppCustomizeSheet(
            entry = entry,
            onSave = { label, icon -> menu.onCustomize(entry.app.key, label, icon) },
            previewIcon = menu.previewIcon,
            onDismiss = { customizing = null },
        )
    }
}

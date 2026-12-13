package nickrout.lenslauncher.apps

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import nickrout.lenslauncher.R
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.launcher.AppShortcut
import nickrout.lenslauncher.settings.components.GridUnit
import nickrout.lenslauncher.settings.components.IconSize
import nickrout.lenslauncher.settings.components.MenuShape
import nickrout.lenslauncher.settings.components.StrokeWidth
import nickrout.lenslauncher.settings.components.Symbol
import nickrout.lenslauncher.settings.pro.ProChip
import nickrout.lenslauncher.settings.pro.ProFeature

/** What an [AppMenu] can do with its app. Each closes the menu first. */
class AppMenuActions(
    val loadShortcuts: suspend (AppKey) -> List<AppShortcut> = { emptyList() },
    val onShortcut: (AppShortcut) -> Unit = {},
    val onAppInfo: (AppKey) -> Unit = {},
    val onHiddenChange: (AppKey, Boolean) -> Unit = { _, _ -> },
    val onUninstall: (AppKey) -> Unit = {},
    /** Opens the Customize sheet, or null where customizing isn't offered (before Pro is on sale). */
    val onCustomize: ((AppKey) -> Unit)? = null,
    /** Locks the app or removes its lock, or null where locking isn't offered (before Pro is on sale). */
    val onLockChange: ((AppKey, Boolean) -> Unit)? = null,
    /** Customizing and locking need Pro, which isn't owned: they show a Pro chip and call [onLocked] instead. */
    val proLocked: Boolean = false,
    val onLocked: (ProFeature) -> Unit = {},
)

/**
 * The one menu for an app, wherever it's opened: the app's shortcuts (loaded as it opens, and only there when Lens
 * Launcher is the home app), then App info, Customize, Lock or Remove lock, Hide or Show, and Uninstall.
 *
 * @param locked whether the app is locked (see AppEntry.locked)
 */
@Composable
fun AppMenu(
    app: AppKey,
    hidden: Boolean,
    expanded: Boolean,
    onDismiss: () -> Unit,
    actions: AppMenuActions,
    locked: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val shortcuts by produceState(emptyList(), app, expanded) {
        value = if (expanded) actions.loadShortcuts(app) else emptyList()
    }
    fun run(action: () -> Unit): () -> Unit = {
        onDismiss()
        action()
    }
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = MenuShape,
        containerColor = colors.background,
        // Outlined, so it stands apart from a page of the same color, where its shadow barely shows in the dark.
        border = BorderStroke(StrokeWidth, colors.secondary),
    ) {
        shortcuts.forEach { shortcut ->
            DropdownMenuItem(
                text = { Text(shortcut.label, color = colors.primary) },
                leadingIcon = {
                    val icon = shortcut.icon
                    if (icon != null) {
                        Image(remember(icon) { icon.asImageBitmap() }, null, Modifier.size(IconSize))
                    } else {
                        Symbol(R.drawable.ic_open_in_new, contentDescription = null, tint = colors.primary)
                    }
                },
                onClick = run { actions.onShortcut(shortcut) },
            )
        }
        if (shortcuts.isNotEmpty()) {
            HorizontalDivider(
                thickness = StrokeWidth,
                color = colors.secondary,
                modifier = Modifier.padding(horizontal = GridUnit * 2, vertical = GridUnit),
            )
        }
        Item(R.drawable.ic_info, R.string.app_info, run { actions.onAppInfo(app) })
        actions.onCustomize?.let { customize ->
            Item(
                R.drawable.ic_edit,
                R.string.customize,
                run { if (actions.proLocked) actions.onLocked(ProFeature.CUSTOMIZE_APPS) else customize(app) },
                trailing = if (actions.proLocked) {
                    { ProChip() }
                } else {
                    null
                },
            )
        }
        actions.onLockChange?.let { change ->
            Item(
                if (locked) R.drawable.ic_lock_open_right else R.drawable.ic_lock,
                if (locked) R.string.remove_lock else R.string.lock_app,
                run { if (actions.proLocked) actions.onLocked(ProFeature.LOCKED_APPS) else change(app, !locked) },
                trailing = if (actions.proLocked) {
                    { ProChip() }
                } else {
                    null
                },
            )
        }
        if (hidden) {
            Item(R.drawable.ic_visibility, R.string.show_on_home, run { actions.onHiddenChange(app, false) })
        } else {
            Item(R.drawable.ic_visibility_off, R.string.hide_from_home, run { actions.onHiddenChange(app, true) })
        }
        Item(R.drawable.ic_delete, R.string.uninstall, run { actions.onUninstall(app) })
    }
}

@Composable
private fun Item(icon: Int, label: Int, onClick: () -> Unit, trailing: (@Composable () -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    DropdownMenuItem(
        text = { Text(stringResource(label), color = colors.primary) },
        leadingIcon = { Symbol(icon, contentDescription = null, tint = colors.primary) },
        trailingIcon = trailing,
        onClick = onClick,
    )
}

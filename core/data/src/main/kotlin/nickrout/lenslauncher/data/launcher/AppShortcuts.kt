package nickrout.lenslauncher.data.launcher

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.os.Bundle
import android.os.UserManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.apps.IconRenderer
import nickrout.lenslauncher.data.di.DefaultDispatcher
import nickrout.lenslauncher.data.settings.IconShape

/** One of an app's shortcuts, as its long-press menu shows them. */
data class AppShortcut(val app: AppKey, val id: String, val label: String, val icon: Bitmap?)

/** An app's shortcuts. Only the home app may read or start them, so without that role there are none. */
interface AppShortcuts {

    /** Up to [MAX_SHORTCUTS] of [app]'s shortcuts: those it declares first, then dynamic ones, each by rank. */
    suspend fun shortcutsFor(app: AppKey): List<AppShortcut>

    /** @return false when the shortcut could not be started */
    fun start(shortcut: AppShortcut, sourceBounds: Rect? = null, options: Bundle? = null): Boolean

    companion object {
        /** As many as Pixel Launcher shows. */
        const val MAX_SHORTCUTS = 4
    }
}

@Singleton
class AndroidAppShortcuts @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val launcherApps: LauncherApps,
    private val userManager: UserManager,
    @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher,
) : AppShortcuts {

    override suspend fun shortcutsFor(app: AppKey): List<AppShortcut> = withContext(dispatcher) {
        val user = userManager.getUserForSerialNumber(app.userSerial) ?: return@withContext emptyList()
        val query = LauncherApps.ShortcutQuery()
            .setPackage(app.packageName)
            .setActivity(app.component)
            .setQueryFlags(
                LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC,
            )
        val found = try {
            if (!launcherApps.hasShortcutHostPermission()) return@withContext emptyList()
            launcherApps.getShortcuts(query, user).orEmpty()
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: IllegalStateException) {
            // The profile is locked.
            emptyList()
        }
        val density = context.resources.displayMetrics.densityDpi
        val iconPx = (ICON_SIZE_DP * context.resources.displayMetrics.density).toInt()
        found.filter { it.isEnabled }
            .sortedWith(compareBy<ShortcutInfo> { !it.isDeclaredInManifest }.thenBy { it.rank })
            .take(AppShortcuts.MAX_SHORTCUTS)
            .map { info ->
                val icon = try {
                    // Adaptive shortcut icons are circles, as in Pixel Launcher's menus.
                    launcherApps.getShortcutIconDrawable(info, density)?.let { drawable ->
                        if (drawable is AdaptiveIconDrawable) {
                            IconRenderer.renderShaped(drawable, iconPx, IconShape.CIRCLE)
                        } else {
                            IconRenderer.render(drawable, iconPx)
                        }
                    }
                } catch (_: RuntimeException) {
                    null
                }
                val label = info.shortLabel?.toString().orEmpty().ifBlank { info.longLabel?.toString().orEmpty() }
                AppShortcut(app, info.id, label, icon)
            }
            .filter { it.label.isNotBlank() }
    }

    override fun start(shortcut: AppShortcut, sourceBounds: Rect?, options: Bundle?): Boolean {
        val user = userManager.getUserForSerialNumber(shortcut.app.userSerial) ?: return false
        return try {
            launcherApps.startShortcut(shortcut.app.packageName, shortcut.id, sourceBounds, options, user)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalStateException) {
            false
        }
    }

    private companion object {
        /** Drawn at the menu's icon size. */
        const val ICON_SIZE_DP = 24
    }
}

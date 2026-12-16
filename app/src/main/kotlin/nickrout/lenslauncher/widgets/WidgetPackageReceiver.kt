package nickrout.lenslauncher.widgets

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import nickrout.lenslauncher.data.di.ApplicationScope
import nickrout.lenslauncher.data.widgets.WidgetRepository

/**
 * When an app is uninstalled, Android drops its widgets, so the widgets page removes them too rather than offering to
 * add back a widget whose app is gone. Android sends this even when Lens Launcher isn't running, and never for an
 * update. Widgets from apps not yet installed, as after a restore, stay until the app arrives.
 */
@AndroidEntryPoint
class WidgetPackageReceiver : BroadcastReceiver() {

    @Inject lateinit var cleanup: WidgetCleanup

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_PACKAGE_FULLY_REMOVED) return
        val packageName = intent.data?.schemeSpecificPart ?: return
        val pending = goAsync()
        cleanup.appRemoved(packageName, Process.myUserHandle()) { pending.finish() }
    }
}

/** Removes an uninstalled app's widgets from the page and frees their IDs. */
class WidgetCleanup @Inject constructor(
    private val widgets: WidgetRepository,
    private val host: WidgetHost,
    private val users: UserManager,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    fun appRemoved(packageName: String, user: UserHandle, done: () -> Unit = {}) {
        scope.launch {
            try {
                widgets.removeApp(packageName, users.getSerialNumberForUser(user)).forEach { id ->
                    // Android has usually deleted the ID already.
                    val _ = runCatching { host.delete(id) }
                }
            } finally {
                done()
            }
        }
    }
}

package nickrout.lenslauncher.widgets

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import nickrout.lenslauncher.data.di.ApplicationScope
import nickrout.lenslauncher.data.widgets.WidgetRepository

/**
 * After a backup is restored, Android gives Lens Launcher's widgets new IDs and sends their old and new IDs here, so
 * the widgets page can find them again. Any it can't map show "Tap to add again" in their place.
 */
@AndroidEntryPoint
class WidgetRestoreReceiver : BroadcastReceiver() {

    @Inject lateinit var widgets: WidgetRepository

    @Inject @ApplicationScope
    lateinit var scope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AppWidgetManager.ACTION_APPWIDGET_HOST_RESTORED) return
        if (intent.getIntExtra(AppWidgetManager.EXTRA_HOST_ID, -1) != WidgetHost.HOST_ID) return
        val oldIds = intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_OLD_IDS) ?: return
        val newIds = intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS) ?: return
        if (oldIds.size != newIds.size) return
        val pending = goAsync()
        scope.launch {
            try {
                widgets.remap(oldIds, newIds)
            } finally {
                pending.finish()
            }
        }
    }
}

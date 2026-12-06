package nickrout.lenslauncher.data.launcher

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import android.os.UserManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import nickrout.lenslauncher.data.apps.AppKey

interface AppLauncher {
    /** @return false when the app could not be started */
    fun launch(key: AppKey, sourceBounds: Rect?, options: Bundle?): Boolean

    fun openAppInfo(key: AppKey): Boolean

    fun uninstall(key: AppKey): Boolean
}

@Singleton
class AndroidAppLauncher @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val launcherApps: LauncherApps,
    private val userManager: UserManager,
) : AppLauncher {

    override fun launch(key: AppKey, sourceBounds: Rect?, options: Bundle?): Boolean = attempt { user ->
        launcherApps.startMainActivity(key.component, user, sourceBounds, options)
    }(key)

    override fun openAppInfo(key: AppKey): Boolean = attempt { user ->
        launcherApps.startAppDetailsActivity(key.component, user, null, null)
    }(key)

    override fun uninstall(key: AppKey): Boolean = attempt { user ->
        val intent = Intent(Intent.ACTION_DELETE, Uri.fromParts("package", key.packageName, null))
            .putExtra(Intent.EXTRA_USER, user)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }(key)

    private fun attempt(block: (android.os.UserHandle) -> Unit): (AppKey) -> Boolean = { key ->
        val user = userManager.getUserForSerialNumber(key.userSerial)
        if (user == null) {
            false
        } else {
            try {
                block(user)
                true
            } catch (_: ActivityNotFoundException) {
                false
            } catch (_: SecurityException) {
                false
            } catch (_: IllegalStateException) {
                false
            }
        }
    }
}

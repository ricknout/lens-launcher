package nickrout.lenslauncher.home

import android.annotation.SuppressLint
import android.content.Context
import java.lang.reflect.Method

/**
 * Pulls down the notification shade, as swiping down on the status bar does. Android has no public way to, so this
 * calls StatusBarManager's hidden expandNotificationsPanel, as other launchers do, with the EXPAND_STATUS_BAR
 * permission. Where a version of Android blocks it, [available] is false and the gesture isn't offered.
 */
object NotificationShade {

    // Reflection on a hidden method: there's no public API for this, and where it's blocked the lookup fails.
    @SuppressLint("PrivateApi", "DiscouragedPrivateApi")
    private val expand: Method? = runCatching {
        Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel")
    }.getOrNull()

    val available: Boolean get() = expand != null

    /** @return false if the shade couldn't be opened */
    @SuppressLint("WrongConstant")
    fun open(context: Context): Boolean {
        val method = expand ?: return false
        val manager = context.getSystemService("statusbar") ?: return false
        return runCatching { method.invoke(manager) }.isSuccess
    }
}

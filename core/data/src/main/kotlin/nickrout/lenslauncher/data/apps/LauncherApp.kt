package nickrout.lenslauncher.data.apps

import android.content.ComponentName
import android.graphics.Bitmap
import androidx.annotation.ColorInt
import nickrout.lenslauncher.data.settings.LauncherSettings

/** Identifies one launchable activity for one user profile. */
data class AppKey(val packageName: String, val className: String, val userSerial: Long) {
    val component: ComponentName get() = ComponentName(packageName, className)

    /** Stable string form used as the database primary key. */
    val id: String get() = "$packageName/$className#$userSerial"
}

/** A launchable activity as reported by the platform, with its rendered icon. */
data class LauncherApp(
    val key: AppKey,
    val label: String,
    val installTime: Long,
    val icon: Bitmap,
    @param:ColorInt val dominantColor: Int,
    val isWorkProfile: Boolean = false,
    /** The category the app declares to Android (`ApplicationInfo.category`), or [NO_CATEGORY]. */
    val category: Int = NO_CATEGORY,
) {
    companion object {
        /** `ApplicationInfo.CATEGORY_UNDEFINED`: the app declares no category. */
        const val NO_CATEGORY = -1
    }
}

/** A [LauncherApp] together with what the user has done with it. */
data class AppEntry(
    val app: LauncherApp,
    val hidden: Boolean = false,
    val openCount: Long = 0,
    val lastOpenedAt: Long? = null,
    /** Place in the custom order, or null for apps not yet placed. */
    val position: Int? = null,
    /** The name the user gave the app, kept even while it isn't shown (without Pro). */
    val customLabel: String? = null,
    /** Whether the user gave the app an icon of their own, kept even while it isn't shown. */
    val customIcon: Boolean = false,
    /** The app's own name, whatever [app]'s label shows. */
    val originalLabel: String = app.label,
    /** The app's own icon, whatever [app]'s icon shows. */
    val originalIcon: Bitmap = app.icon,
    /**
     * Whether opening the app asks for the user's fingerprint, face or screen lock: it's locked, and Pro is owned.
     * Without Pro the lock is kept but doesn't apply.
     */
    val locked: Boolean = false,
    /** The user's folder the app is in, or null. Kept even while folders aren't shown (without Pro). */
    val folderId: Long? = null,
) {
    fun isNew(nowMs: Long): Boolean = openCount == 0L && app.installTime >= nowMs - LauncherSettings.NEW_APP_DURATION_MS
}

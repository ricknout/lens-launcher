package nickrout.lenslauncher.settings

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager

/**
 * Opens the system's wallpaper and style picker (Pixel's Wallpaper & style, or the device maker's equivalent),
 * where the wallpaper and the system colours that the app's palette follows are chosen.
 *
 * Several apps handle [Intent.ACTION_SET_WALLPAPER] (Photos, the live wallpaper list, the picker itself), so a
 * plain intent would show a chooser. Launchers target the system picker instead; there's no public API naming
 * it, so this picks the handler the way a launcher would, falling back to the chooser if it can't tell.
 */
object WallpaperPicker {

    /** Lists only live wallpapers, so it's never the picker a launcher means. */
    private const val LIVE_WALLPAPER_PICKER = "com.android.wallpaper.livepicker"

    /** The intent to start, or null when nothing on the device can set a wallpaper. */
    fun intent(context: Context): Intent? {
        val base = Intent(Intent.ACTION_SET_WALLPAPER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val handlers = context.packageManager.queryIntentActivities(base, PackageManager.MATCH_DEFAULT_ONLY)
        if (handlers.isEmpty()) return null
        val picker = handlers.map { it.activityInfo }.firstOrNull { info ->
            val system = info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0
            system && info.packageName != LIVE_WALLPAPER_PICKER && "wallpaper" in info.packageName.lowercase()
        }
        return if (picker != null) {
            Intent(base).setComponent(ComponentName(picker.packageName, picker.name))
        } else {
            base
        }
    }
}

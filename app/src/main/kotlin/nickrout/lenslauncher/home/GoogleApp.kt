package nickrout.lenslauncher.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.AdaptiveIconDrawable
import android.os.Build
import androidx.core.graphics.createBitmap
import nickrout.lenslauncher.data.apps.AppEntry
import nickrout.lenslauncher.data.apps.AppKey

/**
 * The Google app, which home's Google button and two-finger swipe right open. Its home is the Discover feed: Pixel
 * Launcher shows that feed as a page beside its home screen, but Google offers no way for other launchers to, so Lens
 * Launcher opens the app instead.
 */
object GoogleApp {
    const val PACKAGE = "com.google.android.googlequicksearchbox"

    /** The Google app's own entry among [apps], or null if it isn't installed. A work profile's copy doesn't count. */
    fun keyIn(apps: Collection<AppEntry>): AppKey? =
        apps.firstOrNull { it.app.key.packageName == PACKAGE && !it.app.isWorkProfile }?.app?.key

    /**
     * The Google app's G, from its icon's monochrome layer (Android 13+), [sizePx] square and opaque where the G is,
     * for tinting as a symbol. Lens Launcher doesn't bundle Google's logo, so this is the installed app's own. Null
     * where the icon has no such layer.
     */
    fun glyph(context: Context, sizePx: Int): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        val icon = try {
            context.packageManager.getApplicationIcon(PACKAGE)
        } catch (_: Exception) {
            return null
        }
        val monochrome = (icon as? AdaptiveIconDrawable)?.monochrome ?: return null
        // The layer is drawn on an adaptive icon's 108-unit canvas, its G within the middle; draw that canvas larger
        // than the bitmap, so the G fills it as a symbol fills its own.
        val canvasPx = (sizePx * ADAPTIVE_CANVAS / GLYPH_SPAN).toInt()
        val inset = (canvasPx - sizePx) / 2
        val bitmap = createBitmap(sizePx, sizePx)
        val canvas = android.graphics.Canvas(bitmap)
        monochrome.setBounds(-inset, -inset, canvasPx - inset, canvasPx - inset)
        monochrome.draw(canvas)
        return bitmap
    }

    /** An adaptive icon's canvas, in its own units. */
    private const val ADAPTIVE_CANVAS = 108f

    /** How much of that canvas a symbol's box takes, so the G sits in it as a symbol does. */
    private const val GLYPH_SPAN = 48f
}

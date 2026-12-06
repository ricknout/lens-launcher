package nickrout.lenslauncher.ui

import android.app.Activity
import android.os.Build
import android.view.View
import androidx.core.view.WindowCompat

/**
 * Draws the window behind the system bars, as androidx.activity's `enableEdgeToEdge` does, but without the window
 * APIs Android 15 deprecates (`setStatusBarColor` and the like). Play flags those wherever they appear in a bundle,
 * even behind a version check.
 *
 * From Android 15 an app targeting it is edge-to-edge already. Below that, the theme makes the bars transparent and
 * lets the window into the display cutout, and the layout flags set here put content behind the bars.
 */
fun Activity.drawEdgeToEdge(lightSystemBars: Boolean) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
        val decor = window.decorView
        @Suppress("DEPRECATION")
        decor.systemUiVisibility = decor.systemUiVisibility or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }
    setLightSystemBars(lightSystemBars)
}

/** Uses dark system bar icons when [light] (for a light background), and light icons otherwise. */
fun Activity.setLightSystemBars(light: Boolean) {
    WindowCompat.getInsetsController(window, window.decorView).apply {
        isAppearanceLightStatusBars = light
        isAppearanceLightNavigationBars = light
    }
}

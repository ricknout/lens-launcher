package nickrout.lenslauncher.data.apps

import android.annotation.SuppressLint
import android.content.ComponentCallbacks
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.annotation.ColorInt
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import nickrout.lenslauncher.data.settings.SettingsRepository
import nickrout.lenslauncher.data.settings.ThemeMode

/**
 * The colors of a monochrome icon: its shape is filled with [fill] and its symbol drawn in [symbol]. They're Pixel
 * Launcher's themed-icon tones, tinted from the system's accent, so they stand apart from groups, which are filled with
 * Lens Launcher's neutral background.
 */
data class IconTones(@param:ColorInt val fill: Int, @param:ColorInt val symbol: Int) {

    companion object {
        /** Android's default blue palette (no wallpaper colors), for Android 11 and below. */
        val FALLBACK_LIGHT = IconTones(fill = 0xFFC1E8FF.toInt(), symbol = 0xFF004C69.toInt())
        val FALLBACK_DARK = IconTones(fill = 0xFF40484C.toInt(), symbol = 0xFFC1E8FF.toInt())

        /**
         * The [dark] or light tones, from the system palette through [systemColor] where there is one: only on Android
         * 12+, which has those colors.
         */
        @SuppressLint("InlinedApi")
        fun of(dark: Boolean, systemColor: ((Int) -> Int)?): IconTones = when {
            systemColor == null -> if (dark) FALLBACK_DARK else FALLBACK_LIGHT

            dark -> IconTones(
                fill = systemColor(android.R.color.system_neutral2_700),
                symbol = systemColor(android.R.color.system_accent1_100),
            )

            else -> IconTones(
                fill = systemColor(android.R.color.system_accent1_100),
                symbol = systemColor(android.R.color.system_accent1_700),
            )
        }
    }
}

/** The monochrome icon tones for Lens Launcher's current theme, as it and the system's colors change. */
interface IconTonesSource {
    val tones: Flow<IconTones>
}

@Singleton
class ThemeIconTones @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
) : IconTonesSource {

    override val tones: Flow<IconTones> = combine(
        settings.settings.map { it.themeMode }.distinctUntilChanged(),
        configurationChanges(),
    ) { mode, configuration ->
        val dark = when (mode) {
            ThemeMode.SYSTEM ->
                configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
                    Configuration.UI_MODE_NIGHT_YES

            ThemeMode.LIGHT -> false

            ThemeMode.DARK -> true
        }
        val systemColor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) context::getColor else null
        IconTones.of(dark, systemColor)
    }.distinctUntilChanged()

    /** The app's configuration now and on every change: night mode, and new wallpaper colors on Android 12+. */
    private fun configurationChanges(): Flow<Configuration> = callbackFlow {
        val callbacks = object : ComponentCallbacks {
            override fun onConfigurationChanged(newConfig: Configuration) {
                trySend(Configuration(newConfig))
            }

            @Deprecated("Deprecated in Java")
            override fun onLowMemory() = Unit
        }
        trySend(Configuration(context.resources.configuration))
        context.registerComponentCallbacks(callbacks)
        awaitClose { context.unregisterComponentCallbacks(callbacks) }
    }.conflate()
}

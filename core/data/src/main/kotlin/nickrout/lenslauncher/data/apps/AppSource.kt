package nickrout.lenslauncher.data.apps

import android.graphics.Bitmap
import kotlinx.coroutines.flow.Flow
import nickrout.lenslauncher.data.settings.IconShape

/** The platform's list of launchable activities. */
interface AppSource {

    /** Emits once on collection, then whenever installed apps, profiles or the locale change. */
    val changes: Flow<Unit>

    /** Emits when the date changes, for icon packs whose calendar icons show the day. */
    val dateChanges: Flow<Unit>

    /**
     * Loads every app with its icon in [iconShape], drawn from the icon pack in [iconPack] if there is one. With
     * [monochrome], an app's own icon is drawn as a monochrome one in those tones; a pack's icons stay as they are.
     */
    suspend fun loadApps(iconShape: IconShape, iconPack: String?, monochrome: IconTones? = null): List<LauncherApp>

    /**
     * App [key]'s icon as [loadApps] draws it, but at [sizePx], or null if the app isn't there. For the lens, which
     * magnifies icons past the size they're loaded at.
     */
    suspend fun renderIcon(
        key: AppKey,
        sizePx: Int,
        iconShape: IconShape,
        iconPack: String?,
        monochrome: IconTones? = null,
    ): Bitmap? = null
}

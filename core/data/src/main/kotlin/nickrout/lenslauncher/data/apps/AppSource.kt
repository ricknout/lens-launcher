package nickrout.lenslauncher.data.apps

import kotlinx.coroutines.flow.Flow
import nickrout.lenslauncher.data.settings.IconShape

/** The platform's list of launchable activities. */
interface AppSource {

    /** Emits once on collection, then whenever installed apps, profiles or the locale change. */
    val changes: Flow<Unit>

    /** Emits when the date changes, for icon packs whose calendar icons show the day. */
    val dateChanges: Flow<Unit>

    /** Loads every app with its icon in [iconShape], drawn from the icon pack in [iconPack] if there is one. */
    suspend fun loadApps(iconShape: IconShape, iconPack: String?): List<LauncherApp>
}

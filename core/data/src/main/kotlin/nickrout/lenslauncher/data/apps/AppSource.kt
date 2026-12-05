package nickrout.lenslauncher.data.apps

import kotlinx.coroutines.flow.Flow
import nickrout.lenslauncher.data.settings.IconShape

/** The platform's list of launchable activities. */
interface AppSource {

    /** Emits once on collection, then whenever installed apps, profiles or the locale change. */
    val changes: Flow<Unit>

    suspend fun loadApps(iconShape: IconShape): List<LauncherApp>
}

package nickrout.lenslauncher.data.apps

import kotlinx.coroutines.flow.Flow

/** The platform's list of launchable activities. */
interface AppSource {

    /** Emits once on collection, then whenever installed apps, profiles or the locale change. */
    val changes: Flow<Unit>

    suspend fun loadApps(iconPackPackage: String?): List<LauncherApp>
}

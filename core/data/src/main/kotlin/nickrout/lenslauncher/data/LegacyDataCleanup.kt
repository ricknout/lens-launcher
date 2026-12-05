package nickrout.lenslauncher.data

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Removes data left behind by Lens Launcher 3.x, which 4.0 does not migrate. */
class LegacyDataCleanup @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    fun run() {
        LEGACY_DATABASES.forEach { name ->
            if (context.getDatabasePath(name).exists()) context.deleteDatabase(name)
        }
        context.deleteSharedPreferences("${context.packageName}_preferences")
    }

    companion object {
        val LEGACY_DATABASES = listOf("app_persistent.db")
    }
}

package nickrout.lenslauncher

import android.app.Application
import android.os.StrictMode
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import nickrout.lenslauncher.data.LegacyDataCleanup
import nickrout.lenslauncher.data.di.ApplicationScope

@HiltAndroidApp
class LensApplication : Application() {

    @Inject lateinit var legacyDataCleanup: LegacyDataCleanup

    @Inject @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    override fun onCreate() {
        if (BuildConfig.DEBUG) enableStrictMode()
        super.onCreate()
        applicationScope.launch(Dispatchers.IO) { legacyDataCleanup.run() }
    }

    private fun enableStrictMode() {
        StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().build())
        StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectAll().penaltyLog().build())
    }
}

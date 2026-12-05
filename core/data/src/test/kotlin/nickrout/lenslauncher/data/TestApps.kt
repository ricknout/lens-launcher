package nickrout.lenslauncher.data

import android.graphics.Bitmap
import android.graphics.Color
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onSubscription
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.apps.AppSource
import nickrout.lenslauncher.data.apps.LauncherApp
import nickrout.lenslauncher.data.settings.IconShape
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.data.settings.SettingsRepository

fun testApp(
    label: String,
    installTime: Long = 0,
    color: Int = Color.BLACK,
    pkg: String = "com.example.${label.lowercase()}",
): LauncherApp = LauncherApp(
    key = AppKey(pkg, "$pkg.MainActivity", 0),
    label = label,
    installTime = installTime,
    icon = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888),
    dominantColor = color,
)

class FakeAppSource(var apps: List<LauncherApp> = emptyList()) : AppSource {
    private val trigger = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    var loads = 0
        private set
    val lastIconShape = MutableStateFlow<IconShape?>(null)

    override val changes: Flow<Unit> = trigger.onSubscription { emit(Unit) }

    override suspend fun loadApps(iconShape: IconShape): List<LauncherApp> {
        loads++
        lastIconShape.value = iconShape
        return apps
    }

    fun notifyChanged() {
        trigger.tryEmit(Unit)
    }
}

class FakeSettingsRepository(initial: LauncherSettings = LauncherSettings()) : SettingsRepository {
    override val settings = MutableStateFlow(initial)

    override suspend fun update(transform: (LauncherSettings) -> LauncherSettings) {
        settings.value = transform(settings.value).normalized()
    }
}

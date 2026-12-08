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
    val loadCount = MutableStateFlow(0)
    val loads: Int get() = loadCount.value
    val lastIconShape = MutableStateFlow<IconShape?>(null)
    val lastIconPack = MutableStateFlow<String?>(null)
    private val dateTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    override val changes: Flow<Unit> = trigger.onSubscription { emit(Unit) }

    override val dateChanges: Flow<Unit> = dateTrigger

    override suspend fun loadApps(iconShape: IconShape, iconPack: String?): List<LauncherApp> {
        loadCount.value++
        lastIconShape.value = iconShape
        lastIconPack.value = iconPack
        return apps
    }

    fun notifyChanged() {
        trigger.tryEmit(Unit)
    }

    /** Whether anything is listening for date changes. */
    val dateSubscribers get() = dateTrigger.subscriptionCount

    fun notifyDateChanged() {
        dateTrigger.tryEmit(Unit)
    }
}

class FakeSettingsRepository(initial: LauncherSettings = LauncherSettings()) : SettingsRepository {
    override val settings = MutableStateFlow(initial)

    override suspend fun update(transform: (LauncherSettings) -> LauncherSettings) {
        settings.value = transform(settings.value).normalized()
    }
}

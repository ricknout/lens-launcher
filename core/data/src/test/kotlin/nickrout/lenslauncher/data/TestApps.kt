package nickrout.lenslauncher.data

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.onSubscription
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.apps.AppSource
import nickrout.lenslauncher.data.apps.CustomIcons
import nickrout.lenslauncher.data.apps.IconTones
import nickrout.lenslauncher.data.apps.IconTonesSource
import nickrout.lenslauncher.data.apps.LauncherApp
import nickrout.lenslauncher.data.pro.ProEvent
import nickrout.lenslauncher.data.pro.ProRepository
import nickrout.lenslauncher.data.pro.ProState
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

    val lastMonochrome = MutableStateFlow<IconTones?>(null)

    override suspend fun loadApps(iconShape: IconShape, iconPack: String?, monochrome: IconTones?): List<LauncherApp> {
        loadCount.value++
        lastIconShape.value = iconShape
        lastIconPack.value = iconPack
        lastMonochrome.value = monochrome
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

class FakeIconTones(initial: IconTones = IconTones.FALLBACK_LIGHT) : IconTonesSource {
    override val tones = MutableStateFlow(initial)
}

class FakeSettingsRepository(initial: LauncherSettings = LauncherSettings()) : SettingsRepository {
    override val settings = MutableStateFlow(initial)

    override suspend fun update(transform: (LauncherSettings) -> LauncherSettings) {
        settings.value = transform(settings.value).normalized()
    }
}

/** Pro, switched on and off by tests. Starts as [initial]. */
class FakeProRepository(initial: ProState = ProState.FREE) : ProRepository {
    override val offered: Boolean = true
    override val state = MutableStateFlow(initial)
    override val price = MutableStateFlow<String?>(null)
    override val purchasable = MutableStateFlow(true)
    override val events: Flow<ProEvent> = emptyFlow()

    override fun refresh() = Unit

    override fun purchase(activity: Activity) {
        state.value = ProState.PRO
    }

    override fun restore() = Unit
}

/** Custom icons kept in memory: each saved source becomes a solid icon, and a source named "unreadable" fails. */
class FakeCustomIcons : CustomIcons {
    val saved = mutableMapOf<String, Uri>()

    override suspend fun save(id: String, source: Uri): Boolean {
        if (source.toString() == "unreadable") return false
        saved[id] = source
        return true
    }

    override suspend fun delete(id: String) {
        saved.remove(id)
    }

    override suspend fun render(id: String, version: Long, shape: IconShape, sizePx: Int): Bitmap? = if (id in
        saved
    ) {
        Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
    } else {
        null
    }

    override suspend fun preview(source: Uri, shape: IconShape, sizePx: Int): Bitmap? = null
}

package nickrout.lenslauncher

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Bundle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import nickrout.lenslauncher.data.apps.AppEntry
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.apps.AppRepository
import nickrout.lenslauncher.data.apps.CustomIcons
import nickrout.lenslauncher.data.apps.IconChange
import nickrout.lenslauncher.data.apps.IconRenderer
import nickrout.lenslauncher.data.apps.LauncherApp
import nickrout.lenslauncher.data.iconpack.IconPack
import nickrout.lenslauncher.data.iconpack.IconPackInfo
import nickrout.lenslauncher.data.iconpack.IconPackRepository
import nickrout.lenslauncher.data.launcher.AppLauncher
import nickrout.lenslauncher.data.launcher.AppShortcut
import nickrout.lenslauncher.data.launcher.AppShortcuts
import nickrout.lenslauncher.data.launcher.HomeRole
import nickrout.lenslauncher.data.pro.ProEvent
import nickrout.lenslauncher.data.pro.ProRepository
import nickrout.lenslauncher.data.pro.ProState
import nickrout.lenslauncher.data.settings.IconShape
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.data.settings.SettingsRepository

private val palette = intArrayOf(
    0xFFE53935.toInt(),
    0xFF8E24AA.toInt(),
    0xFF3949AB.toInt(),
    0xFF039BE5.toInt(),
    0xFF00897B.toInt(),
    0xFF7CB342.toInt(),
    0xFFFDD835.toInt(),
    0xFFFB8C00.toInt(),
)

/** A round, solid-color icon so screenshots are deterministic, rendered with its shadow as real app icons are. */
fun fakeIcon(index: Int, size: Int = 96): Bitmap = IconRenderer.renderShaped(
    AdaptiveIconDrawable(ColorDrawable(palette[index % palette.size]), null),
    size,
    IconShape.CIRCLE,
    shadow = true,
)

fun fakeApp(index: Int, label: String = "App $index", installTime: Long = 0): LauncherApp = LauncherApp(
    key = AppKey("com.example.app$index", "com.example.app$index.Main", 0),
    label = label,
    installTime = installTime,
    icon = fakeIcon(index),
    dominantColor = palette[index % palette.size],
)

class FakeAppRepository(entries: List<AppEntry>? = null) : AppRepository {
    override val apps = MutableStateFlow(entries)
    val launches = mutableListOf<AppKey>()

    override suspend fun setHidden(key: AppKey, hidden: Boolean) {
        apps.value = apps.value?.map { if (it.app.key == key) it.copy(hidden = hidden) else it }
    }

    override suspend fun unhideAll() {
        apps.value = apps.value?.map { it.copy(hidden = false) }
    }

    override suspend fun setOrder(keys: List<AppKey>) {
        apps.value = apps.value?.map { entry -> entry.copy(position = keys.indexOf(entry.app.key).takeIf { it >= 0 }) }
    }

    override suspend fun customize(key: AppKey, label: String?, icon: IconChange): Boolean {
        apps.value = apps.value?.map {
            if (it.app.key ==
                key
            ) {
                it.copy(customLabel = label, app = it.app.copy(label = label ?: it.originalLabel))
            } else {
                it
            }
        }
        return true
    }

    override suspend fun recordLaunch(key: AppKey) {
        launches += key
        apps.value = apps.value?.map { if (it.app.key == key) it.copy(openCount = it.openCount + 1) else it }
    }
}

/** Pro, switched on and off by tests. */
class FakeProRepository(initial: ProState = ProState.FREE) : ProRepository {
    override val offered: Boolean = true
    override val state = MutableStateFlow(initial)
    override val price = MutableStateFlow<String?>("$4.99")
    override val purchasable = MutableStateFlow(true)
    override val events: Flow<ProEvent> = emptyFlow()

    override fun refresh() = Unit

    override fun purchase(activity: Activity) {
        state.value = ProState.PRO
    }

    override fun restore() = Unit
}

class FakeSettingsRepository(initial: LauncherSettings = LauncherSettings()) : SettingsRepository {
    override val settings = MutableStateFlow(initial)

    override suspend fun update(transform: (LauncherSettings) -> LauncherSettings) {
        settings.value = transform(settings.value).normalized()
    }
}

class FakeAppLauncher(var succeeds: Boolean = true) : AppLauncher {
    val launched = mutableListOf<Pair<AppKey, Rect?>>()
    val infoOpened = mutableListOf<AppKey>()
    val uninstalled = mutableListOf<AppKey>()

    override fun launch(key: AppKey, sourceBounds: Rect?, options: Bundle?): Boolean {
        if (succeeds) launched += key to sourceBounds
        return succeeds
    }

    override fun openAppInfo(key: AppKey): Boolean = infoOpened.add(key)

    override fun uninstall(key: AppKey): Boolean = uninstalled.add(key)
}

fun fakeIconPack(index: Int, label: String): IconPackInfo =
    IconPackInfo("com.example.pack$index", label, fakeIcon(index, size = 120))

class FakeIconPackRepository(var packs: List<IconPackInfo> = emptyList()) : IconPackRepository {
    var listings = 0
        private set

    override suspend fun availablePacks(iconShape: IconShape): List<IconPackInfo> {
        listings++
        return packs
    }

    override suspend fun load(packageName: String): IconPack? = null
}

class FakeHomeRole(var isDefault: Boolean = false) : HomeRole {
    override fun isDefaultHome(): Boolean = isDefault
    override fun requestIntent(): Intent = Intent("fake.REQUEST_HOME")
}

/** Shortcuts set by tests, with those started recorded. */
class FakeAppShortcuts(private val byApp: Map<AppKey, List<AppShortcut>> = emptyMap()) : AppShortcuts {
    val started = mutableListOf<AppShortcut>()

    override suspend fun shortcutsFor(app: AppKey): List<AppShortcut> = byApp[app].orEmpty()

    override fun start(shortcut: AppShortcut, sourceBounds: Rect?, options: Bundle?): Boolean {
        started += shortcut
        return true
    }
}

/** Custom icons that are never saved or read. */
class FakeCustomIcons : CustomIcons {
    override suspend fun save(id: String, source: Uri): Boolean = true

    override suspend fun delete(id: String) = Unit

    override suspend fun render(id: String, version: Long, shape: IconShape, sizePx: Int): Bitmap? = null

    override suspend fun preview(source: Uri, shape: IconShape, sizePx: Int): Bitmap? = null
}

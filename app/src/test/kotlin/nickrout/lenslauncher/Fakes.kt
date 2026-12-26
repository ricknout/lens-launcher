package nickrout.lenslauncher

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Bundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.stateIn
import nickrout.lenslauncher.data.apps.AppEntry
import nickrout.lenslauncher.data.apps.AppGrouper
import nickrout.lenslauncher.data.apps.AppKey
import nickrout.lenslauncher.data.apps.AppRepository
import nickrout.lenslauncher.data.apps.CustomIcons
import nickrout.lenslauncher.data.apps.Folder
import nickrout.lenslauncher.data.apps.HomeNode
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
import nickrout.lenslauncher.data.settings.GroupingType
import nickrout.lenslauncher.data.settings.IconShape
import nickrout.lenslauncher.data.settings.LauncherSettings
import nickrout.lenslauncher.data.settings.SettingsRepository
import nickrout.lenslauncher.data.widgets.HomeWidget
import nickrout.lenslauncher.data.widgets.WidgetRepository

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
    override val folders = MutableStateFlow<List<Folder>>(emptyList())

    /** How [homeNodes] groups, as the grouping setting would (with Pro). */
    val grouping = MutableStateFlow(GroupingType.NONE)

    /** Whether [homeNodes] makes a group of a single app, as the setting would. */
    val groupSingleApps = MutableStateFlow(false)

    private val scope = CoroutineScope(Dispatchers.Unconfined)

    override val homeNodes: StateFlow<List<HomeNode>?> =
        combine(apps, folders, grouping, groupSingleApps) { apps, folders, grouping, singleApps ->
            apps?.let { all -> AppGrouper.group(all.filterNot { it.hidden }, grouping, folders, singleApps) }
        }.stateIn(scope, SharingStarted.Eagerly, null)

    override suspend fun createFolder(name: String): Long {
        val id = (folders.value.maxOfOrNull { it.id } ?: 0) + 1
        folders.value += Folder(id, name.trim(), folders.value.size)
        return id
    }

    override suspend fun renameFolder(id: Long, name: String) {
        folders.value = folders.value.map { if (it.id == id) it.copy(name = name.trim()) else it }
    }

    override suspend fun deleteFolder(id: Long) {
        folders.value = folders.value.filterNot { it.id == id }
        apps.value = apps.value?.map { if (it.folderId == id) it.copy(folderId = null) else it }
    }

    override suspend fun moveToFolder(key: AppKey, folderId: Long?) {
        apps.value = apps.value?.map { if (it.app.key == key) it.copy(folderId = folderId) else it }
    }

    override suspend fun setHidden(key: AppKey, hidden: Boolean) {
        apps.value = apps.value?.map { if (it.app.key == key) it.copy(hidden = hidden) else it }
    }

    override suspend fun setLocked(key: AppKey, locked: Boolean) {
        apps.value = apps.value?.map { if (it.app.key == key) it.copy(locked = locked) else it }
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
    override val price = MutableStateFlow<String?>("$2.99")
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

class FakeWidgetRepository(initial: List<HomeWidget> = emptyList()) : WidgetRepository {
    override val widgets = MutableStateFlow(initial)

    override suspend fun add(widget: HomeWidget) {
        widgets.value += widget
    }

    override suspend fun replace(oldId: Int, widget: HomeWidget) {
        widgets.value = widgets.value.map {
            if (it.id == oldId) widget.copy(colSpan = it.colSpan, rowSpan = it.rowSpan) else it
        }
    }

    override suspend fun remove(id: Int) {
        widgets.value = widgets.value.filterNot { it.id == id }
    }

    override suspend fun resize(id: Int, colSpan: Int, rowSpan: Int) {
        widgets.value = widgets.value.map { if (it.id == id) it.copy(colSpan = colSpan, rowSpan = rowSpan) else it }
    }

    override suspend fun reorder(ids: List<Int>) {
        val byId = widgets.value.associateBy { it.id }
        widgets.value = ids.mapNotNull(byId::get)
    }

    override suspend fun remap(oldIds: IntArray, newIds: IntArray) {
        val ids = oldIds.zip(newIds).toMap()
        widgets.value = widgets.value.map { it.copy(id = ids[it.id] ?: it.id) }
    }

    override suspend fun removeApp(packageName: String, userSerial: Long): List<Int> {
        val (gone, kept) = widgets.value.partition {
            it.provider.packageName == packageName && it.userSerial == userSerial
        }
        widgets.value = kept
        return gone.map { it.id }
    }
}

fun fakeWidget(id: Int, colSpan: Int = 2, rowSpan: Int = 2) =
    HomeWidget(id, colSpan, rowSpan, ComponentName("com.example", "com.example.Widget$id"), 0L)

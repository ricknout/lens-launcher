package nickrout.lenslauncher.data.iconpack

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Xml
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import nickrout.lenslauncher.data.di.IoDispatcher
import javax.inject.Inject
import javax.inject.Singleton

interface IconPackRepository {
    suspend fun availablePacks(): List<IconPackInfo>

    /** Loads (and caches) the pack, or returns null if it is not installed or unreadable. */
    suspend fun load(packageName: String): IconPack?
}

@Singleton
class AndroidIconPackRepository @Inject constructor(
    private val packageManager: PackageManager,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher,
) : IconPackRepository {

    private val mutex = Mutex()
    private var cached: IconPack? = null

    override suspend fun availablePacks(): List<IconPackInfo> = withContext(dispatcher) {
        ICON_PACK_ACTIONS
            .flatMap { packageManager.queryIntentActivities(Intent(it), 0) }
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .map { IconPackInfo(it.packageName, packageManager.getApplicationLabel(it).toString()) }
            .sortedBy { it.label.lowercase() }
    }

    override suspend fun load(packageName: String): IconPack? = mutex.withLock {
        cached?.takeIf { it.info.packageName == packageName }?.let { return it }
        withContext(dispatcher) { read(packageName) }.also { cached = it }
    }

    @SuppressLint("DiscouragedApi") // appfilter is only addressable by name.
    private fun read(packageName: String): IconPack? = runCatching {
        val appInfo = packageManager.getApplicationInfo(packageName, 0)
        val resources = packageManager.getResourcesForApplication(appInfo)
        val xmlId = resources.getIdentifier("appfilter", "xml", packageName)
        val filter = if (xmlId != 0) {
            resources.getXml(xmlId).use { AppFilter.parse(it) }
        } else {
            resources.assets.open("appfilter.xml").use { stream ->
                val parser = Xml.newPullParser()
                parser.setInput(stream, "utf-8")
                AppFilter.parse(parser)
            }
        }
        IconPack(IconPackInfo(packageName, packageManager.getApplicationLabel(appInfo).toString()), resources, filter)
    }.getOrNull()

    companion object {
        val ICON_PACK_ACTIONS = listOf(
            "org.adw.launcher.THEMES",
            "com.gau.go.launcherex.theme",
            "com.novalauncher.THEME",
        )
    }
}

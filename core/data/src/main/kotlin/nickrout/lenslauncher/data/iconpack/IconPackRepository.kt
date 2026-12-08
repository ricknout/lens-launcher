package nickrout.lenslauncher.data.iconpack

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.content.res.Resources
import android.graphics.Bitmap
import android.os.Build
import android.util.Xml
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import nickrout.lenslauncher.data.apps.IconRenderer
import nickrout.lenslauncher.data.di.IoDispatcher
import nickrout.lenslauncher.data.settings.IconShape
import org.xmlpull.v1.XmlPullParser

/** An installed icon pack as offered for choosing: its app [icon], rendered as app icons are in settings. */
data class IconPackInfo(val packageName: String, val label: String, val icon: Bitmap)

interface IconPackRepository {

    /** Every installed icon pack with an appfilter, sorted by label, its icon rendered in [iconShape]. */
    suspend fun availablePacks(iconShape: IconShape): List<IconPackInfo>

    /** The pack in [packageName], or null if it isn't installed or has no readable appfilter. */
    suspend fun load(packageName: String): IconPack?
}

@Singleton
class AndroidIconPackRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val packageManager: PackageManager,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher,
) : IconPackRepository {

    private val mutex = Mutex()

    /** The pack last loaded, kept until another is chosen or this one is updated. */
    private var cached: Pair<Long, IconPack>? = null

    override suspend fun availablePacks(iconShape: IconShape): List<IconPackInfo> = withContext(dispatcher) {
        val iconPx = (PICKER_ICON_DP * context.resources.displayMetrics.density).toInt()
        ICON_PACK_INTENTS
            .flatMap(::queryActivities)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName != context.packageName && it.enabled }
            .filter(::hasAppFilter)
            .map { info ->
                IconPackInfo(
                    packageName = info.packageName,
                    label = packageManager.getApplicationLabel(info).toString(),
                    icon = IconRenderer.renderShaped(
                        packageManager.getApplicationIcon(info),
                        iconPx,
                        iconShape,
                        shadow = true,
                    ),
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    override suspend fun load(packageName: String): IconPack? = mutex.withLock {
        withContext(dispatcher) {
            val info = applicationInfo(packageName) ?: return@withContext null.also { cached = null }
            val updated = lastUpdateTime(packageName)
            cached?.takeIf { (time, pack) -> pack.packageName == packageName && time == updated }
                ?.let { return@withContext it.second }
            read(info)?.also { cached = updated to it }
        }
    }

    private fun read(info: ApplicationInfo): IconPack? {
        val resources = resourcesOf(info) ?: return null
        val filter = appFilterParser(resources, info.packageName)?.let { parser ->
            try {
                AppFilter.parse(parser)
            } finally {
                (parser as? AutoCloseable)?.close()
            }
        } ?: return null
        if (filter.size == 0 && !filter.hasFallback) return null
        return IconPack(info.packageName, resources, filter)
    }

    /** Packs keep appfilter.xml as a compiled resource in res/xml, or as a plain file in assets. */
    @SuppressLint("DiscouragedApi") // appfilter is addressable only by name.
    private fun appFilterParser(resources: Resources, packageName: String): XmlPullParser? {
        val id = resources.getIdentifier(APP_FILTER, "xml", packageName)
        if (id != 0) return runCatching { resources.getXml(id) }.getOrNull()
        return try {
            val stream = resources.assets.open("$APP_FILTER.xml")
            Xml.newPullParser().apply { setInput(stream.bufferedReader()) }
        } catch (_: IOException) {
            null
        }
    }

    @SuppressLint("DiscouragedApi")
    private fun hasAppFilter(info: ApplicationInfo): Boolean {
        val resources = resourcesOf(info) ?: return false
        if (resources.getIdentifier(APP_FILTER, "xml", info.packageName) != 0) return true
        return runCatching { resources.assets.list("")?.contains("$APP_FILTER.xml") == true }.getOrDefault(false)
    }

    private fun resourcesOf(info: ApplicationInfo): Resources? = try {
        packageManager.getResourcesForApplication(info)
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    private fun queryActivities(intent: Intent): List<ResolveInfo> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
        }

    private fun applicationInfo(packageName: String): ApplicationInfo? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getApplicationInfo(packageName, 0)
        }
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    private fun lastUpdateTime(packageName: String): Long = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0)).lastUpdateTime
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0).lastUpdateTime
        }
    } catch (_: PackageManager.NameNotFoundException) {
        0L
    }

    companion object {
        private const val APP_FILTER = "appfilter"
        private const val PICKER_ICON_DP = 48

        /**
         * The intents icon packs declare so launchers can find them. Packs pick from these (most declare several),
         * so querying them all finds packs made for any launcher. Each needs a matching `<queries>` entry in the
         * app manifest, or Android 11 and later hides the packs.
         */
        val ICON_PACK_INTENTS: List<Intent> = listOf(
            Intent("org.adw.launcher.THEMES"),
            Intent("org.adw.launcher.icons.ACTION_PICK_ICON"),
            Intent("com.novalauncher.THEME"),
            Intent("com.teslacoilsw.launcher.THEME"),
            Intent("com.gau.go.launcherex.theme"),
            Intent("com.dlto.atom.launcher.THEME"),
            Intent("com.anddoes.launcher.THEME"),
            Intent("ch.deletescape.lawnchair.ICONPACK"),
            Intent("ginlemon.smartlauncher.THEMES"),
            Intent("home.solo.launcher.free.THEMES"),
            Intent("com.sonymobile.home.ICON_PACK"),
            Intent("com.zeroteam.zerolauncher.theme"),
            Intent("com.vivid.launcher.theme"),
            Intent("com.tsf.shell.themes"),
            Intent("com.gridappsinc.launcher.theme.apk_action"),
            Intent(Intent.ACTION_MAIN).addCategory("com.anddoes.launcher.THEME"),
            Intent(Intent.ACTION_MAIN).addCategory("com.fede.launcher.THEME_ICONPACK"),
        )
    }
}

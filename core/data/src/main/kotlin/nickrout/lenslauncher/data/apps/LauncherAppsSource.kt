package nickrout.lenslauncher.data.apps

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.util.DisplayMetrics
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toDrawable
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext
import nickrout.lenslauncher.data.di.DefaultDispatcher
import nickrout.lenslauncher.data.iconpack.IconPack
import nickrout.lenslauncher.data.iconpack.IconPackRepository
import nickrout.lenslauncher.data.settings.IconShape

@Singleton
class LauncherAppsSource @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val launcherApps: LauncherApps,
    private val userManager: UserManager,
    private val packageManager: PackageManager,
    private val iconPacks: IconPackRepository,
    @param:DefaultDispatcher private val dispatcher: CoroutineDispatcher,
) : AppSource {

    override val changes: Flow<Unit> = callbackFlow {
        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) {
                trySend(Unit)
            }
            override fun onPackageAdded(packageName: String, user: UserHandle) {
                trySend(Unit)
            }
            override fun onPackageChanged(packageName: String, user: UserHandle) {
                trySend(Unit)
            }
            override fun onPackagesAvailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) {
                trySend(Unit)
            }
            override fun onPackagesUnavailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) {
                trySend(Unit)
            }
            override fun onPackagesSuspended(packageNames: Array<String>, user: UserHandle) {
                trySend(Unit)
            }
            override fun onPackagesUnsuspended(packageNames: Array<String>, user: UserHandle) {
                trySend(Unit)
            }
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(Unit)
            }
        }
        val filter = IntentFilter().apply {
            PROFILE_ACTIONS.forEach(::addAction)
            addAction(Intent.ACTION_LOCALE_CHANGED)
        }
        // Collected on a background dispatcher, which has no Looper: callbacks must be given one explicitly.
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        trySend(Unit)
        awaitClose {
            launcherApps.unregisterCallback(callback)
            context.unregisterReceiver(receiver)
        }
    }.conflate()

    override val dateChanges: Flow<Unit> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(Unit)
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        awaitClose { context.unregisterReceiver(receiver) }
    }.conflate()

    override suspend fun loadApps(iconShape: IconShape, iconPack: String?, monochrome: IconTones?): List<LauncherApp> =
        withContext(dispatcher) {
            val pack = iconPack?.let { iconPacks.load(it) }
            val day = LocalDate.now().dayOfMonth
            val density = context.resources.displayMetrics.densityDpi
            val iconSizePx = (ICON_SIZE_DP * context.resources.displayMetrics.density).toInt().coerceAtMost(MAX_ICON_PX)
            val myUser = Process.myUserHandle()
            userManager.userProfiles
                .filterNot { it != myUser && userManager.isQuietModeEnabled(it) }
                .flatMap { user ->
                    val serial = userManager.getSerialNumberForUser(user)
                    launcherApps.getActivityList(null, user).map { info ->
                        coroutineContext.ensureActive()
                        val icon = info.renderIcon(density, iconSizePx, iconShape, pack, day, monochrome)
                        // Sorting by color still means the app's own colors, so read them from a small color icon.
                        val colors = if (monochrome == null) {
                            icon
                        } else {
                            info.renderIcon(density, COLOR_ICON_PX, iconShape, pack, day, null)
                        }
                        info.toLauncherApp(serial, user != myUser, user, iconSizePx, icon, colors)
                    }
                }
        }

    override suspend fun renderIcon(
        key: AppKey,
        sizePx: Int,
        iconShape: IconShape,
        iconPack: String?,
        monochrome: IconTones?,
    ): Bitmap? = withContext(dispatcher) {
        val user = userManager.getUserForSerialNumber(key.userSerial) ?: return@withContext null
        val info = try {
            launcherApps.getActivityList(key.packageName, user).firstOrNull { it.componentName == key.component }
        } catch (_: RuntimeException) {
            null
        } ?: return@withContext null
        val pack = iconPack?.let { iconPacks.load(it) }
        // An app's icon can be bitmaps, made for each density: the largest of them stay sharp the furthest.
        val density = maxOf(context.resources.displayMetrics.densityDpi, DisplayMetrics.DENSITY_XXXHIGH)
        val shaped = info.renderIcon(density, sizePx, iconShape, pack, LocalDate.now().dayOfMonth, monochrome)
        if (user == Process.myUserHandle()) shaped else badged(shaped, user, sizePx)
    }

    /** [shaped] with Android's work badge, as work apps show it. */
    private fun badged(shaped: Bitmap, user: UserHandle, sizePx: Int): Bitmap =
        IconRenderer.render(packageManager.getUserBadgedIcon(shaped.toDrawable(context.resources), user), sizePx)

    /**
     * The app's icon from [pack] if it has one, else drawn on the pack's fallback back and mask if it has those,
     * else the app's own icon in [shape], as a monochrome one in those tones with [monochrome].
     */
    private fun LauncherActivityInfo.renderIcon(
        density: Int,
        sizePx: Int,
        shape: IconShape,
        pack: IconPack?,
        dayOfMonth: Int,
        monochrome: IconTones?,
    ): Bitmap {
        if (pack != null) {
            // A pack's drawable can still fail as it draws. The app's own icon is better than no app.
            try {
                pack.iconFor(componentName, density, dayOfMonth)?.let {
                    return IconRenderer.renderPackIcon(it, sizePx, shape)
                }
                pack.fallbackFor(componentName, density)?.let { f ->
                    return IconRenderer.renderPackFallback(
                        iconOrDefault(density),
                        f.back,
                        f.mask,
                        f.front,
                        f.scale,
                        sizePx,
                        shape,
                    )
                }
            } catch (_: RuntimeException) {
            }
        }
        val own = iconOrDefault(density)
        if (monochrome != null) {
            try {
                return IconRenderer.renderMonochrome(own, sizePx, shape, monochrome)
            } catch (_: RuntimeException) {
            }
        }
        return IconRenderer.renderShaped(own, sizePx, shape, shadow = true)
    }

    /**
     * The app's icon, or Android's default app icon when the app's resources can't be read: an app being updated or
     * removed while apps load can have none, and LauncherActivityInfo.getIcon then throws.
     */
    private fun LauncherActivityInfo.iconOrDefault(density: Int): Drawable = try {
        getIcon(density)
    } catch (_: RuntimeException) {
        packageManager.defaultActivityIcon
    }

    private fun LauncherActivityInfo.toLauncherApp(
        serial: Long,
        isWorkProfile: Boolean,
        user: UserHandle,
        iconSizePx: Int,
        shaped: Bitmap,
        colors: Bitmap,
    ): LauncherApp {
        val icon = if (isWorkProfile) badged(shaped, user, iconSizePx) else shaped
        return LauncherApp(
            key = AppKey(componentName.packageName, componentName.className, serial),
            label = label.toString(),
            installTime = firstInstallTime,
            icon = icon,
            dominantColor = IconRenderer.dominantColor(colors).also { if (colors !== shaped) colors.recycle() },
            isWorkProfile = isWorkProfile,
            category = applicationInfo.category,
        )
    }

    companion object {
        /** Icons are rasterized once at this size; large enough for a magnified lens without excess memory. */
        const val ICON_SIZE_DP = 72
        const val MAX_ICON_PX = 256

        /** The size an app's own colors are read from when its icon is monochrome. */
        private const val COLOR_ICON_PX = 48

        private val PROFILE_ACTIONS = buildList {
            add(Intent.ACTION_MANAGED_PROFILE_ADDED)
            add(Intent.ACTION_MANAGED_PROFILE_REMOVED)
            add(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
            add(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
            add(Intent.ACTION_MANAGED_PROFILE_UNLOCKED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                add(Intent.ACTION_PROFILE_AVAILABLE)
                add(Intent.ACTION_PROFILE_UNAVAILABLE)
            }
        }
    }
}

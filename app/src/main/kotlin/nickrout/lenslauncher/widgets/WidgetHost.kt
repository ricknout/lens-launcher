package nickrout.lenslauncher.widgets

import android.app.Activity
import android.app.ActivityOptions
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.os.UserManager
import android.util.SizeF
import androidx.core.graphics.drawable.toBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import nickrout.lenslauncher.data.di.IoDispatcher
import nickrout.lenslauncher.data.widgets.HomeWidget

/** A widget Lens can add, for the picker: its app, name, optional description and preview. */
class WidgetChoice(
    val info: AppWidgetProviderInfo,
    val appLabel: String,
    val label: String,
    val description: String?,
    val preview: Bitmap?,
)

/**
 * Lens's widget host: allocates, binds and shows widgets, and lists those that can be added. Widgets update only
 * while it [listens][startListening], from Home's start to its stop.
 */
@Singleton
class WidgetHost @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val io: CoroutineDispatcher,
) {
    private val manager: AppWidgetManager = AppWidgetManager.getInstance(context)
    private val host = AppWidgetHost(context, HOST_ID)
    private val users = context.getSystemService(UserManager::class.java)

    fun startListening() {
        // Fails if the widget service is gone, as it can be while the system restarts it; widgets then just don't
        // update until Home starts again.
        runCatching { host.startListening() }
    }

    fun stopListening() {
        runCatching { host.stopListening() }
    }

    fun allocate(): Int = host.allocateAppWidgetId()

    fun delete(id: Int) = host.deleteAppWidgetId(id)

    fun info(id: Int): AppWidgetProviderInfo? = manager.getAppWidgetInfo(id)

    /** Binds [id] to [info]'s provider if Lens may already, without asking. */
    fun bind(id: Int, info: AppWidgetProviderInfo): Boolean =
        manager.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null)

    fun createView(context: Context, id: Int, info: AppWidgetProviderInfo): AppWidgetHostView =
        host.createView(context, id, info)

    /** Whether [info]'s widget must be set up in its own activity before it's added. */
    fun needsConfiguring(info: AppWidgetProviderInfo): Boolean {
        if (info.configure == null) return false
        // Before Android 12 a widget can't say its set-up is optional.
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL == 0
    }

    /** Opens [id]'s set-up activity; the result arrives in [activity]'s onActivityResult as [requestCode]. */
    fun startConfiguring(activity: Activity, id: Int, requestCode: Int): Boolean = try {
        host.startAppWidgetConfigureActivityForResult(activity, id, 0, requestCode, configureOptions())
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

    /**
     * The set-up activity is started through an intent sender the system creates, so from Android 14 the system
     * treats it as a background start and blocks it unless Lens, which is in front, allows it.
     */
    private fun configureOptions(): Bundle? = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA -> ActivityOptions.makeBasic()
            .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_ALWAYS)
            .toBundle()

        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> ActivityOptions.makeBasic()
            .setPendingIntentBackgroundActivityStartMode(
                @Suppress("DEPRECATION") ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED,
            )
            .toBundle()

        else -> null
    }

    fun userSerial(info: AppWidgetProviderInfo): Long = users.getSerialNumberForUser(info.profile)

    /** Every widget that can be added, by app then name, with previews at most [previewPx] on a side. */
    suspend fun choices(previewPx: Int): List<WidgetChoice> = withContext(io) {
        val density = context.resources.displayMetrics.densityDpi
        val pm = context.packageManager
        users.userProfiles.flatMap { manager.getInstalledProvidersForProfile(it) }
            .filterNot { info ->
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER != 0
            }
            .map { info ->
                val app = runCatching {
                    pm.getApplicationLabel(pm.getApplicationInfo(info.provider.packageName, 0)).toString()
                }.getOrDefault(info.provider.packageName)
                val description = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    info.loadDescription(context)?.toString()
                } else {
                    null
                }
                val preview = runCatching {
                    (info.loadPreviewImage(context, density) ?: info.loadIcon(context, density))
                        ?.let { drawable ->
                            drawable.fit(previewPx).let { (w, h) -> drawable.toBitmap(w, h) }
                        }
                }.getOrNull()
                WidgetChoice(info, app, info.loadLabel(pm), description, preview)
            }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, WidgetChoice::appLabel).thenBy { it.label })
    }

    /** The choice for [widget]'s provider, to add a widget whose ID was lost again. */
    suspend fun choiceFor(widget: HomeWidget, previewPx: Int): WidgetChoice? = choices(previewPx).firstOrNull {
        it.info.provider == widget.provider && userSerial(it.info) == widget.userSerial
    }

    private fun android.graphics.drawable.Drawable.fit(maxPx: Int): Pair<Int, Int> {
        val w = intrinsicWidth.takeIf { it > 0 } ?: maxPx
        val h = intrinsicHeight.takeIf { it > 0 } ?: maxPx
        val scale = minOf(1f, maxPx.toFloat() / maxOf(w, h))
        return (w * scale).roundToInt().coerceAtLeast(1) to (h * scale).roundToInt().coerceAtLeast(1)
    }

    companion object {
        /** Lens's widget host ID; the restore broadcast names it. */
        const val HOST_ID = 1024
    }
}

/** Tells [view]'s widget its size in dp, so it can choose a layout to suit. */
fun updateWidgetSize(view: AppWidgetHostView, widthDp: Float, heightDp: Float) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        view.updateAppWidgetSize(Bundle(), listOf(SizeF(widthDp, heightDp)))
    } else {
        @Suppress("DEPRECATION")
        view.updateAppWidgetSize(
            null,
            widthDp.roundToInt(),
            heightDp.roundToInt(),
            widthDp.roundToInt(),
            heightDp.roundToInt(),
        )
    }
}

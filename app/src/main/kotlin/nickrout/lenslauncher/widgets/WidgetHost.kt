package nickrout.lenslauncher.widgets

import android.app.Activity
import android.app.ActivityOptions
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.os.UserManager
import android.util.SizeF
import android.widget.RemoteViews
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.drawable.toBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import nickrout.lenslauncher.data.di.IoDispatcher
import nickrout.lenslauncher.data.widgets.HomeWidget

/** A widget Lens Launcher can add, for the picker: its app, name, optional description and preview. */
class WidgetChoice(
    val info: AppWidgetProviderInfo,
    val appLabel: String,
    val label: String,
    val description: String?,
    val preview: WidgetPreview?,
    /** The size the widget would take on the widgets page, in px. */
    val size: IntSize = IntSize.Zero,
    /** The widgets page's width in px, so previews can be shown at one scale, relative to it. */
    val pageWidth: Int = 0,
)

/** How the picker shows a widget. */
sealed interface WidgetPreview {
    /** The widget's own preview, laid out as the widget would be (Android 12+). */
    class Views(val views: RemoteViews) : WidgetPreview

    /** A picture of the widget. */
    class Image(val bitmap: Bitmap) : WidgetPreview

    /** Its app's icon, for a widget that has no preview. */
    class Icon(val bitmap: Bitmap) : WidgetPreview
}

/**
 * Lens Launcher's widget host: allocates, binds and shows widgets, and lists those that can be added. Widgets update
 * only while it [listens][startListening], from Home's start to its stop.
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
        val _ = runCatching { host.startListening() }
    }

    fun stopListening() {
        val _ = runCatching { host.stopListening() }
    }

    fun allocate(): Int = host.allocateAppWidgetId()

    fun delete(id: Int) = host.deleteAppWidgetId(id)

    fun info(id: Int): AppWidgetProviderInfo? = manager.getAppWidgetInfo(id)

    /** Binds [id] to [info]'s provider if Lens Launcher may already, without asking. */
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
     * treats it as a background start and blocks it unless Lens Launcher, which is in front, allows it.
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

    /**
     * Every widget that can be added, by app then name, with its preview: laid out at the size it would take on
     * [grid], or a picture of it at the size the picker shows it ([previewWidthPx] for a widget as wide as the page,
     * and at most [previewMaxHeightPx] tall), or failing both its app's icon, [iconPx] on a side.
     */
    suspend fun choices(
        previewWidthPx: Int,
        previewMaxHeightPx: Int,
        iconPx: Int,
        grid: WidgetGridSize,
    ): List<WidgetChoice> = withContext(io) {
        val pageWidth = grid.columns * grid.columnPx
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
                // As Pixel Launcher does: the widget's generated preview, then its preview layout, its preview
                // image, and only then its app's icon.
                val (cols, rows) = info.sizeRules().defaultSpans(grid)
                val margin = (WidgetMargin.value * context.resources.displayMetrics.density).roundToInt() * 2
                val size = IntSize(cols * grid.columnPx - margin, rows * grid.rowPx - margin)
                // A picture is loaded only as large as it's shown, since the list is kept.
                val shown = previewScale(size, pageWidth, previewWidthPx, previewMaxHeightPx).let { scale ->
                    IntSize((size.width * scale).roundToInt(), (size.height * scale).roundToInt())
                }
                val preview = (generatedPreview(info) ?: previewLayout(info))?.let(WidgetPreview::Views)
                    ?: info.bitmap(shown) { loadPreviewImage(context, density) }?.let(WidgetPreview::Image)
                    ?: info.bitmap(IntSize(iconPx, iconPx)) { loadIcon(context, density) }?.let(WidgetPreview::Icon)
                WidgetChoice(info, app, info.loadLabel(pm), description, preview, size, pageWidth)
            }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, WidgetChoice::appLabel).thenBy { it.label })
    }

    /**
     * The preview Android 15+ generates from what the widget last published for the picker, which Lens Launcher may
     * read as the home app.
     */
    private fun generatedPreview(info: AppWidgetProviderInfo): RemoteViews? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return null
        val home = AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN
        if (info.generatedPreviewCategories and home == 0) return null
        return runCatching { manager.getWidgetPreview(info.provider, info.profile, home) }.getOrNull()
    }

    /** The layout an Android 12+ widget gives for its preview, shown as the widget itself would be. */
    private fun previewLayout(info: AppWidgetProviderInfo): RemoteViews? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || info.previewLayout == Resources.ID_NULL) return null
        return runCatching { RemoteViews(info.provider.packageName, info.previewLayout) }.getOrNull()
    }

    /** The choice for [widget]'s provider, to add a widget whose ID was lost again. */
    suspend fun choiceFor(widget: HomeWidget, grid: WidgetGridSize): WidgetChoice? =
        choices(previewWidthPx = 1, previewMaxHeightPx = 1, iconPx = 1, grid).firstOrNull {
            it.info.provider == widget.provider && userSerial(it.info) == widget.userSerial
        }

    /** [load]'s drawable as a bitmap that fits in [box], or null if there's none or it fails. */
    private fun AppWidgetProviderInfo.bitmap(box: IntSize, load: AppWidgetProviderInfo.() -> Drawable?): Bitmap? =
        runCatching { load()?.let { drawable -> drawable.fit(box).let { (w, h) -> drawable.toBitmap(w, h) } } }
            .getOrNull()

    private fun Drawable.fit(box: IntSize): Pair<Int, Int> {
        val w = intrinsicWidth.takeIf { it > 0 } ?: box.width
        val h = intrinsicHeight.takeIf { it > 0 } ?: box.height
        val scale = minOf(1f, box.width.toFloat() / w, box.height.toFloat() / h)
        return (w * scale).roundToInt().coerceAtLeast(1) to (h * scale).roundToInt().coerceAtLeast(1)
    }

    companion object {
        /** Lens Launcher's widget host ID; the restore broadcast names it. */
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

/**
 * The scale the picker shows a widget's preview at: one for every widget, so a widget as wide as the page
 * ([pageWidth]) is [widthPx] wide, unless that would make this one taller than [maxHeightPx]; never enlarged.
 */
fun previewScale(size: IntSize, pageWidth: Int, widthPx: Int, maxHeightPx: Int): Float = minOf(
    1f,
    widthPx.toFloat() / maxOf(pageWidth, size.width, 1),
    maxHeightPx.toFloat() / maxOf(size.height, 1),
)

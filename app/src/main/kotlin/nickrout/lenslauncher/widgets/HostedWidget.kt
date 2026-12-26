package nickrout.lenslauncher.widgets

import android.content.res.Configuration
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.viewinterop.AndroidView
import nickrout.lenslauncher.data.widgets.HomeWidget

/**
 * [widget] as its app draws it, told its [size] so it can lay itself out to suit. If Android no longer knows the
 * widget, as after a restore it couldn't map, a placeholder with its app's name offers to add it again.
 */
@Composable
fun HostedWidget(host: WidgetHost, widget: HomeWidget, size: DpSize, onAddAgain: (HomeWidget) -> Unit) {
    val info = remember(widget.id) { host.info(widget.id) }
    if (info == null) {
        val context = LocalContext.current
        val label = remember(widget.provider) {
            runCatching {
                val pm = context.packageManager
                pm.getApplicationLabel(pm.getApplicationInfo(widget.provider.packageName, 0)).toString()
            }.getOrDefault(widget.provider.packageName)
        }
        WidgetPlaceholder(label, onClick = { onAddAgain(widget) })
        return
    }
    // Home handles light and dark itself rather than restarting, but a widget's views are inflated once, with the
    // resources of the theme at the time. So it's created again when the system switches, as Pixel Launcher does:
    // Android hands the new view the widget's latest content, inflated for the new theme.
    val night = LocalConfiguration.current.uiMode and Configuration.UI_MODE_NIGHT_MASK
    key(night) {
        AndroidView(
            factory = { context -> host.createView(context, widget.id, info) },
            update = { view ->
                // The widgets page leaves its own space around widgets (WidgetInset), so its outline can follow their
                // corners; the view's default padding, which varies by Android version and widget, would add to it.
                view.setPadding(0, 0, 0, 0)
                updateWidgetSize(view, size.width.value, size.height.value)
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

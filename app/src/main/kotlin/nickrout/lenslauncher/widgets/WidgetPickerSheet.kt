package nickrout.lenslauncher.widgets

import android.annotation.SuppressLint
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Build
import android.view.MotionEvent
import android.widget.RemoteViews
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.launch
import nickrout.lenslauncher.R
import nickrout.lenslauncher.settings.components.GridUnit
import nickrout.lenslauncher.settings.components.LensBottomSheet
import nickrout.lenslauncher.settings.components.MaxContentWidth
import nickrout.lenslauncher.settings.components.PageMargin
import nickrout.lenslauncher.settings.components.ResultsFromTop
import nickrout.lenslauncher.settings.components.SearchField
import nickrout.lenslauncher.settings.components.SearchFieldBottomPadding
import nickrout.lenslauncher.settings.components.pinnedBelowPadding
import nickrout.lenslauncher.settings.components.sheetContentPadding

/** The tallest a widget's preview is shown in the picker. */
val WidgetPreviewMaxHeight = GridUnit * 30

/** The size of the app icon shown for a widget that has no preview. */
val WidgetIconSize = GridUnit * 6

/**
 * Chooses a widget to add, from a bottom sheet in the settings style: the title and a search field, then each app's
 * name over its widgets, each with its preview over its name and, on Android 12+, description. [choices] is null
 * while they load.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetPickerSheet(choices: List<WidgetChoice>?, onPick: (WidgetChoice) -> Unit, onDismiss: () -> Unit) {
    // Always full height, so it opens ready to scroll and back closes it rather than lowering it.
    val sheetState =
        rememberBottomSheetState(SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    LensBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        // Full height even when a search leaves few widgets, so the sheet doesn't jump as the query changes.
        WidgetPickerList(
            choices,
            onPick = { choice ->
                scope.launch { sheetState.hide() }.invokeOnCompletion {
                    onDismiss()
                    onPick(choice)
                }
            },
            modifier = Modifier.fillMaxHeight(),
        )
    }
}

/** The sheet's content, apart so it can be shown and tested without a window of its own. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WidgetPickerList(choices: List<WidgetChoice>?, onPick: (WidgetChoice) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("") }
    // A widget matches by its name, its app's or its description, as the Apps screen's search matches names.
    val shown = remember(choices, query) {
        val text = query.trim()
        choices?.withIndex()?.filter { (_, choice) ->
            text.isEmpty() || listOfNotNull(choice.label, choice.appLabel, choice.description)
                .any { it.contains(text, ignoreCase = true) }
        }
    }
    // The rows' width inside the margins, found once for the list rather than by each row as it appears.
    var rowWidth by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val padding = sheetContentPadding(bottom = GridUnit * 2)
    val insetPx = with(density) {
        (padding.calculateStartPadding(direction) + padding.calculateEndPadding(direction) + PageMargin * 2).roundToPx()
    }
    val listState = rememberLazyListState()
    ResultsFromTop(listState, query)
    LazyColumn(
        modifier.onSizeChanged { rowWidth = it.width - insetPx },
        state = listState,
        contentPadding = padding,
    ) {
        item(key = "title") {
            Text(
                stringResource(R.string.widgets_title),
                style = MaterialTheme.typography.headlineLarge,
                color = colors.primary,
                modifier = Modifier.semantics {
                    heading()
                }.padding(start = PageMargin, end = PageMargin, bottom = GridUnit),
            )
        }
        // The search stays at the top as the widgets scroll beneath it, as search on home does.
        stickyHeader(key = "search") {
            SearchField(
                query,
                { query = it },
                stringResource(R.string.search_widgets),
                Modifier
                    .pinnedBelowPadding(listState, key = "search", background = colors.background)
                    .padding(start = PageMargin, end = PageMargin, top = GridUnit, bottom = SearchFieldBottomPadding),
            )
        }
        if (shown == null) {
            item(key = "loading") {
                Box(Modifier.fillMaxWidth().padding(GridUnit * 4), contentAlignment = Alignment.Center) {
                    LoadingIndicator()
                }
            }
            return@LazyColumn
        }
        if (shown.isEmpty()) {
            item(key = "none") {
                Text(
                    stringResource(R.string.no_widgets_found),
                    color = colors.secondary,
                    modifier = Modifier.padding(horizontal = PageMargin, vertical = GridUnit * 3),
                )
            }
        }
        // The same widget can appear once per profile, so each is keyed by its place in the full list.
        shown.groupBy { it.value.appLabel }.forEach { (app, widgets) ->
            item(key = "app-$app") {
                Text(
                    app,
                    color = colors.secondary,
                    modifier = Modifier.padding(
                        start = PageMargin,
                        end = PageMargin,
                        top = GridUnit * 3,
                        bottom = GridUnit,
                    ),
                )
            }
            items(widgets, key = { "widget-${it.index}" }) { (_, choice) ->
                WidgetChoiceRow(choice, rowWidth, onClick = { onPick(choice) })
            }
        }
    }
}

@Composable
private fun WidgetChoiceRow(choice: WidgetChoice, widthPx: Int, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = PageMargin, vertical = GridUnit * 2),
        verticalArrangement = Arrangement.spacedBy(GridUnit),
    ) {
        WidgetChoicePreview(choice, widthPx)
        Column {
            Text(choice.label, color = colors.primary)
            choice.description?.takeIf { it.isNotBlank() }?.let { Text(it, color = colors.secondary) }
        }
    }
}

/**
 * [choice]'s preview, at the size the widget would take on the widgets page, all at one scale so a widget as wide
 * as the page fills the row; a tall one is shown no taller than [WidgetPreviewMaxHeight].
 */
@Composable
private fun WidgetChoicePreview(choice: WidgetChoice, widthPx: Int) {
    when (val preview = choice.preview) {
        null -> Unit

        is WidgetPreview.Icon -> Image(
            remember(preview) { preview.bitmap.asImageBitmap() },
            contentDescription = null,
            modifier = Modifier.size(WidgetIconSize),
        )

        else -> {
            val density = LocalDensity.current
            val size =
                choice.size.takeIf { it.width > 0 && it.height > 0 } ?: IntSize(choice.pageWidth, choice.pageWidth / 2)
            val scale = previewScale(
                size,
                choice.pageWidth,
                widthPx,
                with(density) { WidgetPreviewMaxHeight.roundToPx() },
            )
            val shown = with(density) { DpSize((size.width * scale).toDp(), (size.height * scale).toDp()) }
            Box(Modifier.size(shown).clipToBounds()) {
                when (preview) {
                    is WidgetPreview.Views -> WidgetViewsPreview(choice, preview.views, size, scale)

                    is WidgetPreview.Image -> Image(
                        remember(preview) { preview.bitmap.asImageBitmap() },
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        alignment = Alignment.CenterStart,
                        modifier = Modifier.matchParentSize(),
                    )

                    is WidgetPreview.Icon -> Unit
                }
            }
        }
    }
}

/** A widget's own preview, [views], laid out at [size] in px as the widget would be, and drawn at [scale]. */
@Composable
private fun WidgetViewsPreview(choice: WidgetChoice, views: RemoteViews, size: IntSize, scale: Float) {
    AndroidView(
        factory = ::PreviewHostView,
        // Reused for other widgets as the list scrolls, rather than made again for each.
        onReset = {},
        update = { view ->
            view.setAppWidget(AppWidgetManager.INVALID_APPWIDGET_ID, choice.info)
            // As on the widgets page, which leaves its own space around widgets.
            view.setPadding(0, 0, 0, 0)
            // A preview that fails to draw stays blank.
            val _ = runCatching { view.updateAppWidget(views) }
        },
        modifier = Modifier.layout { measurable, _ ->
            val placeable = measurable.measure(Constraints.fixed(size.width, size.height))
            layout((size.width * scale).roundToInt(), (size.height * scale).roundToInt()) {
                placeable.placeWithLayer(0, 0) {
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0f, 0f)
                }
            }
        },
    )
}

/**
 * Shows a widget's preview without taking touches, which go to the row it's in. Some previews are drawn larger than
 * any widget, at a fixed size, for the launcher to scale down (Clock's are ten times too big): one larger than this
 * view is scaled to fit, centered, as Pixel Launcher shows it.
 */
private class PreviewHostView(context: Context) : AppWidgetHostView(context) {
    init {
        // Inflated off the main thread, as Pixel Launcher does, so scrolling doesn't wait for it (Android 10+).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) setExecutor(Dispatchers.Default.asExecutor())
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        val child = getChildAt(0) ?: return
        val width = (right - left - paddingLeft - paddingRight).toFloat()
        val height = (bottom - top - paddingTop - paddingBottom).toFloat()
        val scale = if (child.width > 0 && child.height > 0) {
            minOf(1f, width / child.width, height / child.height)
        } else {
            1f
        }
        child.pivotX = 0f
        child.pivotY = 0f
        child.scaleX = scale
        child.scaleY = scale
        child.translationX = if (scale < 1f) paddingLeft + (width - child.width * scale) / 2 - child.left else 0f
        child.translationY = if (scale < 1f) paddingTop + (height - child.height * scale) / 2 - child.top else 0f
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean = true

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean = false
}

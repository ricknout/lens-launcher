package nickrout.lenslauncher.settings.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

/**
 * A modal bottom sheet in this theme's colors, over a scrim that dims the page behind it.
 *
 * It stops beneath the status bar rather than running under it, so the status bar always sits over the page and
 * keeps the page's icon colors, even for a sheet in another theme, as the Pro sheet is. The navigation bar sits
 * over the sheet, so its icons follow the sheet.
 *
 * The sheet doesn't pad its content for its drag handle or the system bars, since padding would clip scrolling
 * content short of them. Content pads itself by [sheetContentPadding].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LensBottomSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val view = LocalView.current
    val lightStatusBar = remember(view) {
        view.context.findActivity()?.window?.let { WindowCompat.getInsetsController(it, view) }
            ?.isAppearanceLightStatusBars ?: (colors.background.luminance() > 0.5f)
    }
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Top)),
        sheetState = sheetState,
        sheetMaxWidth = MaxContentWidth,
        containerColor = colors.background,
        contentColor = colors.primary,
        tonalElevation = 0.dp,
        scrimColor = colors.scrim.copy(alpha = SCRIM_ALPHA),
        // Drawn over the content below, rather than in a strip of its own that would clip content scrolling up.
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0) },
        properties = ModalBottomSheetProperties(
            isAppearanceLightStatusBars = lightStatusBar,
            isAppearanceLightNavigationBars = colors.background.luminance() > 0.5f,
        ),
    ) {
        Box(Modifier.fillMaxWidth()) {
            Column(content = content)
            // Touches on the handle's strip don't reach content scrolled beneath it, so they drag the sheet, as a
            // handle in a strip of its own would; otherwise a pull on the handle would scroll the content instead.
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(DragHandleHeight)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            do {
                                val event = awaitPointerEvent()
                            } while (event.changes.any { it.pressed })
                        }
                    },
            )
            BottomSheetDefaults.DragHandle(Modifier.align(Alignment.TopCenter), color = colors.secondary)
        }
    }
}

/** The drag handle's height, with Material's 22dp above and below its 4dp bar. */
private val DragHandleHeight = GridUnit * 6

/**
 * A sheet's content padding, for the drag handle and the system bars, cutouts and keyboard it would otherwise run
 * under: [bottom] more after the last item. A scrolling list pads its content by it inside its scroll, so items still scroll beneath
 * the bars; other content pads by it directly.
 *
 * Its top is the drag handle's height: the sheet itself is already beneath the status bar. A side inset counts only where it reaches the sheet, which is centered
 * and at most [MaxContentWidth] wide, so a sheet in the middle of a wide screen isn't pushed in by a cutout or
 * navigation bar at the screen's edge.
 */
@Composable
fun sheetContentPadding(bottom: Dp = 0.dp): PaddingValues {
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val windowWidth = with(density) { LocalWindowInfo.current.containerSize.width.toDp() }
    val margin = ((windowWidth - MaxContentWidth) / 2).coerceAtLeast(0.dp)
    return PaddingValues(
        top = DragHandleHeight,
        start = (insets.calculateStartPadding(direction) - margin).coerceAtLeast(0.dp),
        end = (insets.calculateEndPadding(direction) - margin).coerceAtLeast(0.dp),
        bottom = insets.calculateBottomPadding() + bottom,
    )
}

/** Material's scrim opacity. */
private const val SCRIM_ALPHA = 0.32f

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

package nickrout.lenslauncher.settings.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

/**
 * A modal bottom sheet in this theme's colors, over a scrim that dims the page behind it.
 *
 * It stops beneath the status bar rather than running under it, so the status bar always sits over the page and
 * keeps the page's icon colors, even for a sheet in another theme, as the Pro sheet is. The navigation bar sits
 * over the sheet, so its icons follow the sheet.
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
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.secondary) },
        contentWindowInsets = { WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom) },
        properties = ModalBottomSheetProperties(
            isAppearanceLightStatusBars = lightStatusBar,
            isAppearanceLightNavigationBars = colors.background.luminance() > 0.5f,
        ),
        content = content,
    )
}

/** Material's scrim opacity. */
private const val SCRIM_ALPHA = 0.32f

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

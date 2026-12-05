package nickrout.lenslauncher.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import nickrout.lenslauncher.R
import nickrout.lenslauncher.lens.LensGrid
import nickrout.lenslauncher.lens.LensInsets
import nickrout.lenslauncher.lens.LensItem
import nickrout.lenslauncher.lens.toLensStyle

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    onLaunch: (LensItem, Rect) -> Unit,
    modifier: Modifier = Modifier,
    resetKey: Any? = null,
) {
    val style = state.settings.toLensStyle(MaterialTheme.colorScheme)
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val safe = WindowInsets.safeDrawing
    val insets = LensInsets(
        left = safe.getLeft(density, direction).toFloat(),
        top = safe.getTop(density).toFloat(),
        right = safe.getRight(density, direction).toFloat(),
        bottom = safe.getBottom(density).toFloat(),
    )
    Box(modifier.fillMaxSize()) {
        LensGrid(
            items = state.items,
            style = style,
            onLaunch = onLaunch,
            insets = insets,
            resetKey = resetKey,
            modifier = Modifier.fillMaxSize(),
        )
        if (state.loading) {
            val description = stringResource(R.string.loading_apps)
            LoadingIndicator(
                Modifier
                    .align(Alignment.Center)
                    .semantics { contentDescription = description },
            )
        }
    }
}

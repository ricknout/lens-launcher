package nickrout.lenslauncher.lens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import nickrout.lenslauncher.data.apps.IconRenderer
import nickrout.lenslauncher.data.settings.IconShape

/** The outline of [shape] as a Compose [Path] filling a square of [sizePx], cached across recompositions. */
@Composable
internal fun rememberShapePath(shape: IconShape, sizePx: Float): Path =
    remember(shape, sizePx) { IconRenderer.shapePath(shape, sizePx).asComposePath() }

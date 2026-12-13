package nickrout.lenslauncher.widgets

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The widgets that can be added, kept between openings of the picker so it opens with them at once. Home
 * [refreshes][refresh] it while it's shown and whenever apps change, so it's ready before the picker opens.
 */
@Singleton
class WidgetCatalog @Inject constructor(private val host: WidgetHost) {
    private val _choices = MutableStateFlow<List<WidgetChoice>?>(null)

    /** The widgets that can be added, or null before they've first loaded. */
    val choices: StateFlow<List<WidgetChoice>?> = _choices.asStateFlow()

    /** Lists the widgets again, as [WidgetHost.choices] does; until it's done, the last list stays. */
    suspend fun refresh(previewWidthPx: Int, previewMaxHeightPx: Int, iconPx: Int, grid: WidgetGridSize) {
        _choices.value = host.choices(previewWidthPx, previewMaxHeightPx, iconPx, grid)
    }
}

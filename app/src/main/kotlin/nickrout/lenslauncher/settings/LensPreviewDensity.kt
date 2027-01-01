package nickrout.lenslauncher.settings

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * What the lens preview takes as home's item count, in place of counting home's items, when set. Only the store
 * screenshots set it (through the debug-only StoreScreenshotsEntryPoint), to [TYPICAL_HOME_ITEM_COUNT]: their
 * emulators have about 20 apps, too few for the preview to show what it does on a typical phone.
 */
@Singleton
class LensPreviewDensity @Inject constructor() {
    val homeItemCount = MutableStateFlow<Int?>(null)
}

package nickrout.lenslauncher.pro

import android.app.Activity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import nickrout.lenslauncher.data.pro.ProEvent
import nickrout.lenslauncher.data.pro.ProRepository
import nickrout.lenslauncher.data.pro.ProState

/** Release builds before Pro goes on sale: Pro isn't offered, so it's never mentioned and never unlocked. */
object NotOfferedProRepository : ProRepository {
    override val offered: Boolean = false
    override val state: StateFlow<ProState> = MutableStateFlow(ProState.FREE)
    override val price: StateFlow<String?> = MutableStateFlow(null)
    override val purchasable: StateFlow<Boolean> = MutableStateFlow(false)
    override val events: Flow<ProEvent> = emptyFlow()

    override fun refresh() = Unit

    override fun purchase(activity: Activity) = Unit

    override fun restore() = Unit
}

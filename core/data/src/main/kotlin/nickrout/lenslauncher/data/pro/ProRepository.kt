package nickrout.lenslauncher.data.pro

import android.app.Activity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** Whether this device's Google account owns Lens Launcher Pro. */
enum class ProState {
    /** Not known yet: the cached state hasn't been read. Treated as not owned. */
    UNKNOWN,
    FREE,

    /** Bought with a payment method that hasn't cleared yet, such as cash. Pro stays locked until it does. */
    PENDING,
    PRO,
}

/** One-off outcomes worth telling the user about. */
enum class ProEvent {
    PURCHASE_FAILED,
    RESTORED,
    NOTHING_TO_RESTORE,
    RESTORE_FAILED,
}

/**
 * Lens Launcher Pro, a one-time purchase. The purchase is checked on the device with Google Play, so there's no
 * server and no secret, and the last known state is cached so Pro works offline.
 */
interface ProRepository {
    /** Whether Pro is offered at all. When false, nothing in the app mentions Pro. */
    val offered: Boolean

    val state: StateFlow<ProState>

    /** The price in the user's currency, or null while unknown. */
    val price: StateFlow<String?>

    /** Whether Pro can be bought on this device right now. False without Google Play. */
    val purchasable: StateFlow<Boolean>

    val events: Flow<ProEvent>

    /** Checks the purchase again, as a refund or a pending payment may have changed it. */
    fun refresh()

    fun purchase(activity: Activity)

    /** Like [refresh], but reports the result as a [ProEvent]. */
    fun restore()
}

val ProState.isPro: Boolean get() = this == ProState.PRO

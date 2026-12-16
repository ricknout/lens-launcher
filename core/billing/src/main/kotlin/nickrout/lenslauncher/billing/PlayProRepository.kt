package nickrout.lenslauncher.billing

import android.app.Activity
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import nickrout.lenslauncher.data.di.ApplicationScope
import nickrout.lenslauncher.data.pro.ProEvent
import nickrout.lenslauncher.data.pro.ProRepository
import nickrout.lenslauncher.data.pro.ProState
import nickrout.lenslauncher.data.pro.ProStore

/**
 * Lens Launcher Pro through Google Play Billing: one non-consumable in-app product, [PRODUCT_ID].
 *
 * Purchases are acknowledged as soon as they're seen, since Play refunds any left unacknowledged for three days. The
 * last known state is cached, so Pro works offline and doesn't flicker at launch; a refund or a revoked purchase
 * reverts it to free at the next check.
 */
@Singleton
class PlayProRepository @Inject constructor(
    @ApplicationContext context: Context,
    @ProStore private val dataStore: DataStore<Preferences>,
    @ApplicationScope private val scope: CoroutineScope,
) : ProRepository {

    override val offered: Boolean = true

    private val _state = MutableStateFlow(ProState.UNKNOWN)
    override val state: StateFlow<ProState> = _state.asStateFlow()

    private val _price = MutableStateFlow<String?>(null)
    override val price: StateFlow<String?> = _price.asStateFlow()

    private val _purchasable = MutableStateFlow(false)
    override val purchasable: StateFlow<Boolean> = _purchasable.asStateFlow()

    private val _events = MutableSharedFlow<ProEvent>(extraBufferCapacity = 1)
    override val events: Flow<ProEvent> = _events.asSharedFlow()

    private val queries = Mutex()
    private var details: ProductDetails? = null

    private val client: BillingClient = BillingClient.newBuilder(context)
        .setListener { result, purchases -> scope.launch { onPurchasesUpdated(result, purchases) } }
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        // Reconnects on its own before any call made while the Play Store service is disconnected.
        .enableAutoServiceReconnection()
        .build()

    init {
        scope.launch {
            val cached = dataStore.data.first()[CACHED_PRO] == true
            _state.compareAndSet(ProState.UNKNOWN, if (cached) ProState.PRO else ProState.FREE)
        }
        client.startConnection(
            object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (result.responseCode == BillingResponseCode.OK) refresh() else _purchasable.value = false
                }

                override fun onBillingServiceDisconnected() = Unit
            },
        )
    }

    override fun refresh() {
        scope.launch {
            queryPurchases()
            queryDetails()
        }
    }

    override fun restore() {
        scope.launch {
            val event = when {
                !queryPurchases() -> ProEvent.RESTORE_FAILED
                _state.value == ProState.PRO -> ProEvent.RESTORED
                else -> ProEvent.NOTHING_TO_RESTORE
            }
            _events.emit(event)
        }
    }

    override fun purchase(activity: Activity) {
        scope.launch {
            val product = details ?: queryDetails()
            if (product == null) {
                _events.emit(ProEvent.PURCHASE_FAILED)
                return@launch
            }
            val offer = product.oneTimePurchaseOfferDetailsList?.firstOrNull()
            val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(product)
                .apply { offer?.offerToken?.let { setOfferToken(it) } }
                .build()
            val params = BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(productParams)).build()
            val result = withContext(Dispatchers.Main) { client.launchBillingFlow(activity, params) }
            when (result.responseCode) {
                BillingResponseCode.OK, BillingResponseCode.USER_CANCELED -> Unit
                BillingResponseCode.ITEM_ALREADY_OWNED -> queryPurchases()
                else -> _events.emit(ProEvent.PURCHASE_FAILED)
            }
        }
    }

    private suspend fun onPurchasesUpdated(result: BillingResult, purchases: List<Purchase>?) {
        when (result.responseCode) {
            BillingResponseCode.OK ->
                if (purchases.orEmpty().any {
                        it.isPro()
                    }
                ) {
                    apply(purchases.orEmpty())
                } else {
                    queryPurchases()
                }

            BillingResponseCode.USER_CANCELED -> Unit

            BillingResponseCode.ITEM_ALREADY_OWNED -> queryPurchases()

            else -> _events.emit(ProEvent.PURCHASE_FAILED)
        }
    }

    /** Reads the account's purchases from Play. Returns false if Play couldn't be asked. */
    private suspend fun queryPurchases(): Boolean = queries.withLock {
        val params = QueryPurchasesParams.newBuilder().setProductType(ProductType.INAPP).build()
        val result = client.queryPurchasesAsync(params)
        if (result.billingResult.responseCode != BillingResponseCode.OK) return false
        apply(result.purchasesList)
        true
    }

    private suspend fun queryDetails(): ProductDetails? {
        val product = QueryProductDetailsParams.Product.newBuilder()
            .setProductId(PRODUCT_ID)
            .setProductType(ProductType.INAPP)
            .build()
        val params = QueryProductDetailsParams.newBuilder().setProductList(listOf(product)).build()
        val result = client.queryProductDetails(params)
        val found = result.productDetailsList?.firstOrNull { it.productId == PRODUCT_ID }
        details = found
        _price.value = found?.oneTimePurchaseOfferDetailsList?.firstOrNull()?.formattedPrice
        _purchasable.value = found != null
        return found
    }

    private suspend fun apply(purchases: List<Purchase>) {
        val state = proStateOf(purchases)
        purchases
            .filter { it.isPro() && it.purchaseState == Purchase.PurchaseState.PURCHASED }
            .filterNot { it.isAcknowledged }
            .forEach { purchase ->
                val params = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()
                client.acknowledgePurchase(params)
            }
        _state.value = state
        dataStore.edit { it[CACHED_PRO] = state == ProState.PRO }
    }

    companion object {
        /** The product's ID in Play Console. It can never change or be reused. */
        const val PRODUCT_ID = "pro_lifetime"

        private val CACHED_PRO = booleanPreferencesKey("cached_pro")

        /** Pro once bought and paid for; pending while the payment clears; otherwise free (including refunds). */
        internal fun proStateOf(purchases: List<Purchase>): ProState {
            val pro = purchases.filter { it.isPro() }
            return when {
                pro.any { it.purchaseState == Purchase.PurchaseState.PURCHASED } -> ProState.PRO
                pro.any { it.purchaseState == Purchase.PurchaseState.PENDING } -> ProState.PENDING
                else -> ProState.FREE
            }
        }
    }
}

/** Whether this purchase is of Lens Launcher Pro. */
private fun Purchase.isPro(): Boolean = productsList.any { it.productId == PlayProRepository.PRODUCT_ID }

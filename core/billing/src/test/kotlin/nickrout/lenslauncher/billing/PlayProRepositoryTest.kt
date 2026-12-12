package nickrout.lenslauncher.billing

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.billingclient.api.Purchase
import com.google.common.truth.Truth.assertThat
import nickrout.lenslauncher.data.pro.ProState
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlayProRepositoryTest {

    /** Play's purchase JSON: purchaseState 0 is purchased, 4 is pending. */
    private fun purchase(product: String, state: Int) = Purchase(
        """{"productIds":["$product"],"purchaseState":$state,"purchaseToken":"token-$product","acknowledged":true}""",
        "signature",
    )

    @Test
    fun noPurchases_isFree() {
        assertThat(PlayProRepository.proStateOf(emptyList())).isEqualTo(ProState.FREE)
    }

    @Test
    fun purchasedPro_isPro() {
        val purchases = listOf(purchase(PlayProRepository.PRODUCT_ID, 0))
        assertThat(PlayProRepository.proStateOf(purchases)).isEqualTo(ProState.PRO)
    }

    @Test
    fun pendingPro_isPending() {
        val purchases = listOf(purchase(PlayProRepository.PRODUCT_ID, 4))
        assertThat(PlayProRepository.proStateOf(purchases)).isEqualTo(ProState.PENDING)
    }

    @Test
    fun otherProducts_dontUnlockPro() {
        assertThat(PlayProRepository.proStateOf(listOf(purchase("something_else", 0)))).isEqualTo(ProState.FREE)
    }
}

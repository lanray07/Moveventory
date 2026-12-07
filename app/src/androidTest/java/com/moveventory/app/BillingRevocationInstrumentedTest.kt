package com.moveventory.app

import androidx.test.platform.app.InstrumentationRegistry
import com.amazon.device.iap.internal.model.ReceiptBuilder
import com.amazon.device.iap.model.ProductType
import com.amazon.device.iap.model.Receipt
import com.moveventory.app.billing.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.*
import org.junit.Test
import java.util.Date

// Synthetic SDK receipts exercise client state transitions, not store ownership.
// No purchase is initiated and no production secret is needed.
class BillingRevocationInstrumentedTest {
    @Suppress("UNCHECKED_CAST")
    private fun scenario(cancelledReceipt: String, expectPremium: Boolean) = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val billing = AmazonBilling(context, scope)
        fun field(name: String) = AmazonBilling::class.java.getDeclaredField(name).apply { isAccessible = true }
        val cache = BillingCache(context)
        cache.clear()
        try {
            field("userId").set(billing, "disposable-revocation-user")
            field("stored").set(billing, CachedPurchase("disposable-revocation-user", "newer-repurchase", "synthetic-state-fixture-not-a-valid-lease", 1))
            val state = field("mutable").get(billing) as MutableStateFlow<BillingState>
            state.value = BillingState(premium = true, expiresAt = System.currentTimeMillis() + 60_000)
            val receipt = ReceiptBuilder().setReceiptId(cancelledReceipt).setSku(PremiumPolicy.SKU)
                .setProductType(ProductType.ENTITLED).setPurchaseDate(Date(1_700_000_000_000))
                .setCancelDate(Date()).build()
            AmazonBilling::class.java.getDeclaredMethod("verify", Receipt::class.java, Int::class.javaPrimitiveType, Boolean::class.javaPrimitiveType)
                .apply { isAccessible = true }.invoke(billing, receipt, 0, true)
            withTimeout(30_000) { scope.coroutineContext.job.children.toList().joinAll() }
            assertEquals("Cancellation must affect only the matching cached receipt", expectPremium, billing.isPremium())
            if (expectPremium) assertEquals("newer-repurchase", (field("stored").get(billing) as CachedPurchase).receiptId)
            else { assertNull(field("stored").get(billing)); assertNull(cache.read()) }
        } finally { scope.cancel(); cache.clear() }
    }

    @Test fun olderCancelledPurchaseDoesNotRevokeNewerRepurchase() = scenario("older-refunded-purchase", true)
    @Test fun matchingCancellationRevokesAccessAndCache() = scenario("newer-repurchase", false)
}

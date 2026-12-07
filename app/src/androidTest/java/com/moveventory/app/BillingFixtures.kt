package com.moveventory.app

import com.moveventory.app.billing.AmazonBilling
import com.moveventory.app.billing.BillingMessage
import com.moveventory.app.billing.BillingState
import kotlinx.coroutines.flow.MutableStateFlow

// Only compiled into the instrumentation APK. This is a visual/feature fixture,
// never evidence of an Amazon purchase or receipt verification.
@Suppress("UNCHECKED_CAST")
fun premiumFeatureFixture(model: AppViewModel, enabled: Boolean = true) {
    check(BuildConfig.DEBUG)
    // Prevent real catalog/account callbacks from replacing a visual fixture
    // when this debug APK contains the public production configuration.
    AmazonBilling::class.java.getDeclaredField("configured").apply { isAccessible = true }.setBoolean(model.billing, false)
    model.billing.clearLocal()
    val field = AmazonBilling::class.java.getDeclaredField("mutable").apply { isAccessible = true }
    val state = field.get(model.billing) as MutableStateFlow<BillingState>
    state.value = BillingState(message = if (enabled) BillingMessage.ACTIVE else BillingMessage.READY,
        premium = enabled, expiresAt = if (enabled) System.currentTimeMillis() + 3600_000 else 0)
}

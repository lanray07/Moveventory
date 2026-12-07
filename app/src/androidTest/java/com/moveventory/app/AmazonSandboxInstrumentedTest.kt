package com.moveventory.app

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import android.view.accessibility.AccessibilityNodeInfo
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

// Run only with the local disposable verifier and Amazon App Tester configured.
// Ordinary CI/device suites skip this external-service scenario explicitly.
class AmazonSandboxInstrumentedTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    @Test fun appTesterPurchaseIsVerifiedAndCanBeRestored() {
        org.junit.Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("billing_sandbox") == "true" && BuildConfig.DEBUG && BuildConfig.BILLING_VERIFIER_URL.startsWith("http://127.0.0.1:28767/"))
        val model = ViewModelProvider(rule.activity)[AppViewModel::class.java]
        rule.waitUntil(60_000) { model.billing.state.value.productReady && !model.billing.state.value.busy }
        assertTrue(model.billing.state.value.price.isNotBlank())
        assertFalse(model.billing.isPremium())
        rule.runOnUiThread { model.billing.purchase() }
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        rule.waitUntil(20_000) {
            val root = automation.rootInActiveWindow
            root?.findAccessibilityNodeInfosByText("Get Item")?.any { it.packageName?.toString() == "com.amazon.sdktestclient" } == true
        }
        val root = automation.rootInActiveWindow
        assertTrue("Only the disposable App Tester item may be purchased", root.findAccessibilityNodeInfosByText("disposable sandbox test").isNotEmpty())
        val button = root.findAccessibilityNodeInfosByText("Get Item").first { it.packageName?.toString() == "com.amazon.sdktestclient" }
        assertTrue(button.performAction(AccessibilityNodeInfo.ACTION_CLICK))
        rule.waitUntil(20_000) { automation.rootInActiveWindow?.findAccessibilityNodeInfosByText("Close")?.any { it.packageName?.toString() == "com.amazon.sdktestclient" } == true }
        assertTrue(automation.rootInActiveWindow.findAccessibilityNodeInfosByText("Close").first { it.packageName?.toString() == "com.amazon.sdktestclient" }.performAction(AccessibilityNodeInfo.ACTION_CLICK))
        rule.waitUntil(60_000) { model.billing.isPremium() }
        rule.runOnUiThread { model.billing.clearLocal(); model.billing.refresh(true) }
        rule.waitUntil(60_000) { model.billing.isPremium() && !model.billing.state.value.busy }
        assertEquals(com.moveventory.app.billing.BillingMessage.RESTORED, model.billing.state.value.message)
        qaMode("unavailable")
        rule.runOnUiThread { model.billing.refresh(true) }
        rule.waitUntil(60_000) { !model.billing.state.value.busy && model.billing.state.value.message == com.moveventory.app.billing.BillingMessage.RETRY }
        assertTrue("A valid cached lease survives a temporary verification outage", model.billing.isPremium())
        rule.runOnUiThread { model.billing.clearLocal(); model.billing.refresh(true) }
        rule.waitUntil(60_000) { !model.billing.state.value.busy && model.billing.state.value.message == com.moveventory.app.billing.BillingMessage.RETRY }
        assertFalse("No verified lease means no Premium during an outage", model.billing.isPremium())
        qaMode("healthy")
        rule.runOnUiThread { model.billing.refresh(true) }
        rule.waitUntil(60_000) { model.billing.isPremium() && !model.billing.state.value.busy }
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val folder = java.io.File(context.getExternalFilesDir(null), "validation").apply { mkdirs() }
        java.io.File(folder, "billing-sandbox-result.json").writeText("""{"status":"PASS","source":"Amazon App Tester and live RVS Cloud Sandbox","real_payment":false,"production_billing_tested":false,"scenarios":["store product and price","no grant from product data","purchase verified by RVS","restore","valid cached access during outage","no unverified access during outage","recovery after outage"]}""")
        rule.runOnUiThread { model.billing.clearLocal() }
    }
    private fun qaMode(mode: String) {
        val connection = java.net.URL("http://127.0.0.1:28767/qa/$mode").openConnection() as java.net.HttpURLConnection
        try { connection.requestMethod = "POST"; connection.connectTimeout = 5000; connection.readTimeout = 5000; assertEquals(200, connection.responseCode) }
        finally { connection.disconnect() }
    }
}

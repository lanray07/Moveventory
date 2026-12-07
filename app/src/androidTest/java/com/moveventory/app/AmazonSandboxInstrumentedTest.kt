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
        val selectedUser = selectSandboxUser(3)
        val originalUser = InstrumentationRegistry.getArguments().getString("billing_original_user")?.toIntOrNull()?.takeIf { it in 1..3 } ?: selectedUser
        try {
            rule.runOnUiThread { model.billing.clearLocal(); model.billing.refresh(true) }
            rule.waitUntil(60_000) { model.billing.state.value.productReady && !model.billing.state.value.busy }
            assertTrue(model.billing.state.value.price.isNotBlank())
            if (model.billing.isPremium()) {
                cancelOwnSandboxTransaction(requireNotNull(com.moveventory.app.billing.BillingCache(InstrumentationRegistry.getInstrumentation().targetContext).read()).receiptId)
                rule.runOnUiThread { model.billing.refresh(true) }
                rule.waitUntil(60_000) { !model.billing.state.value.busy }
            }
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
            cancelOwnSandboxTransaction(requireNotNull(com.moveventory.app.billing.BillingCache(InstrumentationRegistry.getInstrumentation().targetContext).read()).receiptId)
            qaMode("unavailable")
            rule.runOnUiThread { model.billing.refresh(true) }
            rule.waitUntil(60_000) { !model.billing.isPremium() && !model.billing.state.value.busy }
            assertFalse("SDK cancellation must revoke cached access even while RVS is unavailable", model.billing.isPremium())
            qaMode("healthy")
            rule.runOnUiThread { model.billing.refresh(true) }
            rule.waitUntil(60_000) { !model.billing.state.value.busy }
            assertFalse("Restore must not reactivate a cancelled purchase", model.billing.isPremium())
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val folder = java.io.File(context.getExternalFilesDir(null), "validation").apply { mkdirs() }
            java.io.File(folder, "billing-sandbox-result.json").writeText("""{"status":"PASS","source":"Amazon App Tester and live RVS Cloud Sandbox","real_payment":false,"production_billing_tested":false,"scenarios":["store product and price","no grant from product data","purchase verified by RVS","restore","valid cached access during outage","no unverified access during outage","recovery after outage","App Tester cancellation revokes during outage","restore does not reactivate cancelled purchase"]}""")
        } finally {
            qaMode("healthy")
            rule.runOnUiThread { model.billing.clearLocal() }
            selectSandboxUser(originalUser)
        }
    }
    private fun scrollTester(root: AccessibilityNodeInfo, forward: Boolean): Boolean {
        if (root.packageName?.toString() != "com.amazon.sdktestclient") return false
        val pending = java.util.ArrayDeque<AccessibilityNodeInfo>().apply { add(root) }
        while (pending.isNotEmpty()) {
            val node = pending.removeFirst()
            if (node.isScrollable) return node.performAction(if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
            for (i in 0 until node.childCount) node.getChild(i)?.let { pending.add(it) }
        }
        return false
    }
    private fun clickNode(node: AccessibilityNodeInfo): Boolean {
        if (node.packageName?.toString() != "com.amazon.sdktestclient" || !node.isVisibleToUser) return false
        if (node.className?.toString() == "android.widget.Button" && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        runCatching { automation.waitForIdle(300, 3000) }
        if (!node.refresh()) return false
        val bounds = android.graphics.Rect().also { node.getBoundsInScreen(it) }
        if (bounds.isEmpty) return false
        val now = android.os.SystemClock.uptimeMillis()
        val down = android.view.MotionEvent.obtain(now, now, android.view.MotionEvent.ACTION_DOWN, bounds.exactCenterX(), bounds.exactCenterY(), 0)
        val up = android.view.MotionEvent.obtain(now, now + 50, android.view.MotionEvent.ACTION_UP, bounds.exactCenterX(), bounds.exactCenterY(), 0)
        down.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
        up.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
        return try { automation.injectInputEvent(down, true) && automation.injectInputEvent(up, true) } finally { down.recycle(); up.recycle() }
    }
    private fun selectSandboxUser(number: Int): Int {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val intent = requireNotNull(context.packageManager.getLaunchIntentForPackage("com.amazon.sdktestclient"))
        context.startActivity(intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK))
        fun click(text: String): Boolean {
            val node = automation.rootInActiveWindow?.findAccessibilityNodeInfosByText(text)
                ?.firstOrNull { it.packageName?.toString() == "com.amazon.sdktestclient" } ?: return false
            return clickNode(node)
        }
        rule.waitUntil(20_000) {
            val root = automation.rootInActiveWindow ?: return@waitUntil false
            if (root.findAccessibilityNodeInfosByText("User Account Settings").any { it.isVisibleToUser }) true
            else { click("Appstore SDK API's"); scrollTester(root, false); false }
        }
        if (automation.rootInActiveWindow.findAccessibilityNodeInfosByText("Amazon User 1").none { it.isVisibleToUser }) {
            rule.waitUntil(10_000) { click("User Account Settings") }
        }
        var previous = 0
        rule.waitUntil(20_000) {
            val root = automation.rootInActiveWindow ?: return@waitUntil false
            previous = (1..3).firstOrNull { n -> root.findAccessibilityNodeInfosByText("Amazon User $n").any { it.isChecked } } ?: 0
            previous != 0
        }
        rule.waitUntil(10_000) { click("Amazon User $number") }
        rule.waitUntil(10_000) { automation.rootInActiveWindow?.findAccessibilityNodeInfosByText("Amazon User $number")?.any { it.isChecked } == true }
        context.startActivity(android.content.Intent(context, MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP))
        return previous
    }
    private fun cancelOwnSandboxTransaction(receiptId: String) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val intent = requireNotNull(context.packageManager.getLaunchIntentForPackage("com.amazon.sdktestclient"))
        context.startActivity(intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK))
        fun clickText(text: String): Boolean {
            val node = automation.rootInActiveWindow?.findAccessibilityNodeInfosByText(text)
                ?.firstOrNull { it.packageName?.toString() == "com.amazon.sdktestclient" } ?: return false
            return clickNode(node)
        }
        rule.waitUntil(20_000) {
            val root = automation.rootInActiveWindow ?: return@waitUntil false
            if (root.findAccessibilityNodeInfosByText("Manage Transactions").any { it.isVisibleToUser }) true
            else { clickText("Appstore SDK API's"); scrollTester(root, false); false }
        }
        if (automation.rootInActiveWindow.findAccessibilityNodeInfosByText("Selected User:").isEmpty()) {
            rule.waitUntil(10_000) { clickText("Manage Transactions") }
        }
        var cancelled = false
        rule.waitUntil(20_000) {
            val nodes = automation.rootInActiveWindow?.findAccessibilityNodeInfosByText(receiptId).orEmpty()
            for (sku in nodes) {
                var parent = sku.parent
                for (level in 0 until 6) {
                    if (cancelled) break
                    val row = parent
                    if (row != null && row.findAccessibilityNodeInfosByText("Sold By:").size == 1 &&
                        row.findAccessibilityNodeInfosByText("com.moveventory.app.debug").isNotEmpty() &&
                        row.findAccessibilityNodeInfosByText("moveventory_premium_lifetime").isNotEmpty()) {
                        val cancel = row.findAccessibilityNodeInfosByText("Cancel").firstOrNull { it.text?.toString() == "Cancel" }
                        if (cancel != null) cancelled = clickNode(cancel)
                    }
                    if (!cancelled) parent = row?.parent
                }
            }
            if (!cancelled) automation.rootInActiveWindow?.let { scrollTester(it, true) }
            cancelled
        }
        rule.waitUntil(20_000) {
            val root = automation.rootInActiveWindow ?: return@waitUntil false
            root.findAccessibilityNodeInfosByText(receiptId).any { receipt ->
                var parent = receipt.parent
                var found = false
                repeat(6) {
                    val row = parent
                    if (row != null && row.findAccessibilityNodeInfosByText("Sold By:").size == 1 && row.findAccessibilityNodeInfosByText("CANCELED").isNotEmpty()) found = true
                    parent = row?.parent
                }
                found
            }
        }
        // Return without purchasing or touching any other app's transactions.
        context.startActivity(android.content.Intent(context, MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP))
    }
    private fun qaMode(mode: String) {
        val connection = java.net.URL("http://127.0.0.1:28767/qa/$mode").openConnection() as java.net.HttpURLConnection
        try { connection.requestMethod = "POST"; connection.connectTimeout = 5000; connection.readTimeout = 5000; assertEquals(200, connection.responseCode) }
        finally { connection.disconnect() }
    }
}

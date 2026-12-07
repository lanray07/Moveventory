package com.moveventory.app

import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import com.google.gson.JsonParser
import com.moveventory.app.billing.LeaseVerifier
import com.moveventory.app.billing.PremiumPolicy
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.net.URL
import javax.net.ssl.HttpsURLConnection

class ProductionBillingEndpointTest {
    @Test fun deviceHttpsVerifiesSignedInactiveReceiptWithoutPurchasing() {
        org.junit.Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("production_billing_probe") == "true" &&
            BuildConfig.BILLING_VERIFIER_URL == "https://moveventory-receipts.lanraybanks.workers.dev/verify")
        val connection = URL(BuildConfig.BILLING_VERIFIER_URL).openConnection() as HttpsURLConnection
        try {
            connection.requestMethod = "POST"; connection.instanceFollowRedirects = false
            connection.connectTimeout = 15_000; connection.readTimeout = 20_000; connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            val user = "moveventory-device-readiness-user"; val receipt = "moveventory-device-readiness-receipt"
            val body = """{"userId":"$user","receiptId":"$receipt","sku":"${PremiumPolicy.SKU}"}""".toByteArray()
            connection.setFixedLengthStreamingMode(body.size); connection.outputStream.use { it.write(body) }
            assertEquals(200, connection.responseCode)
            assertEquals("no-store", connection.getHeaderField("Cache-Control"))
            val response = connection.inputStream.bufferedReader().use { it.readText() }
            assertTrue(response.length <= 16384)
            val token = JsonParser.parseString(response).asJsonObject.get("token").asString
            val lease = LeaseVerifier.verify(token, BuildConfig.BILLING_PUBLIC_KEY, user, receipt, System.currentTimeMillis(), false)
            assertFalse(lease.active); assertEquals("production", lease.environment)
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val folder = File(context.getExternalFilesDir(null), "validation").apply { mkdirs() }
            File(folder, "production-device-https.json").writeText("""{"status":"PASS","model":"${Build.MODEL}","sdk":${Build.VERSION.SDK_INT},"https_and_android_signature_verification":true,"invalid_receipt_inactive":true,"active_purchase_tested":false,"charged_purchase_tested":false}""")
        } finally { connection.disconnect() }
    }
}

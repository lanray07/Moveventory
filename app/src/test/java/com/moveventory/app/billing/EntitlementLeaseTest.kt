package com.moveventory.app.billing

import com.google.gson.Gson
import org.junit.Assert.*
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64

class EntitlementLeaseTest {
    companion object {
        val keys = KeyPairGenerator.getInstance("RSA").apply { initialize(3072) }.generateKeyPair()
        val publicKey = Base64.getEncoder().encodeToString(keys.public.encoded)
        const val now = 1_800_000_000_000L
    }
    private fun token(lease: EntitlementLease): String {
        val payload = Base64.getUrlEncoder().withoutPadding().encodeToString(Gson().toJson(lease).toByteArray())
        val signature = Signature.getInstance("SHA256withRSA").apply { initSign(keys.private); update(payload.toByteArray()) }.sign()
        return payload + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(signature)
    }
    private fun lease() = EntitlementLease(1, "com.moveventory.app", PremiumPolicy.SKU, LeaseVerifier.hash("user"), LeaseVerifier.hash("receipt"), true, "production", now - 1000, now + 86400_000)
    @Test fun validSignedLeaseSurvivesOfflineVerification() {
        assertTrue(LeaseVerifier.verify(token(lease()), publicKey, "user", "receipt", now, false).active)
    }
    @Test fun malformedAndWeakVerificationKeysAreRejectedBeforePurchasing() {
        assertThrows(IllegalArgumentException::class.java) { LeaseVerifier.decodePublicKey("not a valid public key") }
        val weak = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        assertThrows(IllegalArgumentException::class.java) { LeaseVerifier.decodePublicKey(Base64.getEncoder().encodeToString(weak.public.encoded)) }
    }
    @Test fun wrongAccountReceiptProductAppAndExpiredLeasesAreRejected() {
        val initial = lease()
        val cases = listOf(initial.copy(userHash = "other"), initial.copy(receiptHash = "other"), initial.copy(sku = "other"), initial.copy(packageName = "other"),
            initial.copy(expiresAt = now), initial.copy(issuedAt = now + 120_000), initial.copy(expiresAt = now + 31L * 86400_000))
        for (value in cases) assertThrows(IllegalArgumentException::class.java) { LeaseVerifier.verify(token(value), publicKey, "user", "receipt", now, false) }
    }
    @Test fun tamperingAndSandboxLeasesNeverUnlockProduction() {
        val t = token(lease()); val parts = t.split('.')
        val tampered = Base64.getUrlEncoder().withoutPadding().encodeToString("{}".toByteArray()) + "." + parts[1]
        assertThrows(IllegalArgumentException::class.java) { LeaseVerifier.verify(tampered, publicKey, "user", "receipt", now, false) }
        val sandbox = token(lease().copy(environment = "sandbox"))
        assertThrows(IllegalArgumentException::class.java) { LeaseVerifier.verify(sandbox, publicKey, "user", "receipt", now, false) }
        assertTrue(LeaseVerifier.verify(sandbox, publicKey, "user", "receipt", now, true).active)
    }
    @Test fun revocationRemainsInactiveAndDuplicateVerificationIsIdempotent() {
        val t = token(lease().copy(active = false))
        assertFalse(LeaseVerifier.verify(t, publicKey, "user", "receipt", now, false).active)
        assertEquals(LeaseVerifier.verify(t, publicKey, "user", "receipt", now, false), LeaseVerifier.verify(t, publicKey, "user", "receipt", now, false))
    }
    @Test fun freeLimitsOnlyRestrictNewCreation() {
        assertTrue(PremiumPolicy.canCreateProject(false, 0)); assertFalse(PremiumPolicy.canCreateProject(false, 1))
        assertTrue(PremiumPolicy.canCreateBox(false, 19)); assertFalse(PremiumPolicy.canCreateBox(false, 20))
        assertTrue(PremiumPolicy.canCreateBox(true, 1000)); assertTrue(PremiumPolicy.canCreateProject(true, 20))
    }
}

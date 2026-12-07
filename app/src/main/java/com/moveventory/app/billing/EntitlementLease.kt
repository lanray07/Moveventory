package com.moveventory.app.billing

import com.google.gson.Gson
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

data class EntitlementLease(val version: Int, val packageName: String, val sku: String,
    val userHash: String, val receiptHash: String, val active: Boolean, val environment: String,
    val issuedAt: Long, val expiresAt: Long)

object LeaseVerifier {
    fun decodePublicKey(value: String): java.security.PublicKey {
        val key = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(value)))
        require((key as java.security.interfaces.RSAPublicKey).modulus.bitLength() >= 3072)
        return key
    }
    fun hash(value: String) = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    fun verify(token: String, publicKey: String, userId: String, receiptId: String, now: Long, allowSandbox: Boolean): EntitlementLease {
        require(token.length in 1..8192 && publicKey.isNotBlank())
        val parts = token.split('.'); require(parts.size == 2)
        val key = decodePublicKey(publicKey)
        val signature = Signature.getInstance("SHA256withRSA").apply { initVerify(key); update(parts[0].toByteArray(Charsets.US_ASCII)) }
        require(signature.verify(Base64.getUrlDecoder().decode(parts[1])))
        val lease = Gson().fromJson(String(Base64.getUrlDecoder().decode(parts[0]), Charsets.UTF_8), EntitlementLease::class.java)
        require(lease.version == 1 && lease.packageName == "com.moveventory.app" && lease.sku == PremiumPolicy.SKU)
        require(lease.userHash == hash(userId) && lease.receiptHash == hash(receiptId))
        require(lease.environment == "production" || allowSandbox && lease.environment == "sandbox")
        require(lease.issuedAt > 0 && lease.issuedAt <= now + 60_000 && lease.expiresAt > now && lease.expiresAt > lease.issuedAt)
        require(lease.expiresAt - lease.issuedAt <= 30L * 86400_000)
        return lease
    }
}

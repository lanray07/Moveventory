package com.moveventory.app.billing

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.google.gson.Gson
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class CachedPurchase(val userId: String, val receiptId: String, val token: String, val highWater: Long)

class BillingCache(context: Context) {
    companion object {
        private val lock = Any()
        private var version = 0L
    }
    private val file = File(context.noBackupFilesDir, "amazon-entitlement.bin")
    private val aad = "Moveventory billing cache v1".toByteArray()
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey("moveventory-billing-v1", null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder("moveventory-billing-v1", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        }.generateKey()
    }
    fun revision(): Long = synchronized(lock) { version }
    fun read(): CachedPurchase? = synchronized(lock) { runCatching {
        if (!file.isFile || file.length() !in 29..20000) return null
        val bytes = file.readBytes()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12))); updateAAD(aad) }
        Gson().fromJson(String(cipher.doFinal(bytes.copyOfRange(12, bytes.size)), Charsets.UTF_8), CachedPurchase::class.java)
    }.getOrNull() }
    fun write(value: CachedPurchase, expectedRevision: Long): Boolean = synchronized(lock) {
        if (version != expectedRevision) return false
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()); updateAAD(aad) }
        val encrypted = cipher.iv + cipher.doFinal(Gson().toJson(value).toByteArray(Charsets.UTF_8))
        val atomic = android.util.AtomicFile(file)
        val stream = atomic.startWrite()
        try { stream.write(encrypted); atomic.finishWrite(stream) } catch (error: Exception) { atomic.failWrite(stream); throw error }
        true
    }
    fun clear() = synchronized(lock) { version++; android.util.AtomicFile(file).delete() }
}

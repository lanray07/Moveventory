package com.moveventory.app.data

import com.google.gson.Gson
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object Backup {
    const val MAX_BYTES = 30 * 1024 * 1024
    private val magic = "MVBACK01".toByteArray(Charsets.US_ASCII)
    private fun key(password: CharArray, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, 210000, 256)
        return try { SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES") }
        finally { spec.clearPassword() }
    }
    fun encrypt(snapshot: Snapshot, password: CharArray): ByteArray {
        require(password.size >= 12)
        InventoryRepository.validateSnapshot(snapshot)
        val plaintext = Gson().toJson(snapshot).toByteArray(Charsets.UTF_8)
        require(plaintext.size <= MAX_BYTES - 52) { "Backup exceeds the supported size" }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }; val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv)); cipher.updateAAD(magic)
        return magic + salt + iv + cipher.doFinal(plaintext)
    }
    fun decrypt(bytes: ByteArray, password: CharArray): Snapshot {
        require(bytes.size in 53..MAX_BYTES && bytes.take(8).toByteArray().contentEquals(magic))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(password, bytes.copyOfRange(8, 24)), GCMParameterSpec(128, bytes.copyOfRange(24, 36)))
        cipher.updateAAD(magic)
        val snapshot = Gson().fromJson(String(cipher.doFinal(bytes.copyOfRange(36, bytes.size)), Charsets.UTF_8), Snapshot::class.java)
        InventoryRepository.validateSnapshot(snapshot)
        return snapshot
    }
}

package com.moveventory.app.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class AttachmentCipher(private val context:android.content.Context?=null,private val keyAlias:String="moveventory-attachments-v1") {
    private fun file(reference:String):java.io.File {
        require(reference.startsWith(FILE_PREFIX))
        val id=reference.removePrefix(FILE_PREFIX)
        require(com.moveventory.app.domain.BoxQr.parse(com.moveventory.app.domain.BoxQr.create(id))==id)
        return java.io.File(requireNotNull(context).filesDir,"attachment-vault/$id.bin")
    }
    fun local(reference:String)=reference.startsWith(FILE_PREFIX)
    fun delete(reference:String) { if(local(reference)) file(reference).delete() }
    fun cleanExcept(references:List<String>) {
        val folder=context?.let { java.io.File(it.filesDir,"attachment-vault") } ?: return
        val keep=references.filter { local(it) }.map { file(it).name }.toSet()
        folder.listFiles()?.filter { it.isFile && Regex("[0-9a-f-]{36}\\.bin(\\.new|\\.bak)?").matches(it.name) && it.name.removeSuffix(".new").removeSuffix(".bak") !in keep }?.forEach { it.delete() }
    }
    fun estimatedPlaintextBytes(reference:String):Long = if(local(reference)) (file(reference).length()-29).coerceAtLeast(0) else reference.length.toLong()*3/4
    private fun key():SecretKey = synchronized(AttachmentCipher::class.java) {
        val store=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(keyAlias,null) as? SecretKey) ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(keyAlias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        }.generateKey()
    }
    private fun transform(cipher:Cipher,input:ByteArray):ByteArray {
        // Some Fire Keystore providers truncate a large single doFinal(input).
        // Bounded updates preserve the authenticated stream across binder calls.
        val output=java.io.ByteArrayOutputStream(input.size+16)
        var offset=0
        while(offset<input.size) {
            val length=minOf(16*1024,input.size-offset)
            cipher.update(input,offset,length)?.let { output.write(it) }
            offset+=length
        }
        cipher.doFinal()?.let { output.write(it) }
        return output.toByteArray()
    }
    fun encrypt(bytes:ByteArray):String {
        require(bytes.size in 1..MAX_FILE_BYTES)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.ENCRYPT_MODE,key()); cipher.updateAAD(AAD)
        val payload=transform(cipher,bytes); check(payload.size==bytes.size+16)
        val encrypted=byteArrayOf(1)+cipher.iv+payload
        if(context==null) return Base64.encodeToString(encrypted,Base64.NO_WRAP)
        val reference=FILE_PREFIX+com.moveventory.app.domain.BoxQr.newId(); val destination=file(reference)
        check(destination.parentFile!!.isDirectory || destination.parentFile!!.mkdirs())
        val atomic=android.util.AtomicFile(destination); val output=atomic.startWrite()
        try { output.write(encrypted); atomic.finishWrite(output) } catch(error:Exception) { atomic.failWrite(output); throw error } finally { encrypted.fill(0) }
        return reference
    }
    fun decrypt(value:String):ByteArray {
        require(value.length<=10*1024*1024)
        val bytes=if(local(value)) file(value).also { require(it.length() in 30..(MAX_FILE_BYTES+29L)) }.readBytes() else Base64.decode(value,Base64.NO_WRAP)
        require(bytes.size>29 && bytes[0].toInt()==1)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,bytes.copyOfRange(1,13))); cipher.updateAAD(AAD)
        return transform(cipher,bytes.copyOfRange(13,bytes.size)).also { require(it.size==bytes.size-29 && it.size<=MAX_FILE_BYTES) }
    }
    companion object { const val MAX_FILE_BYTES=5*1024*1024; private const val FILE_PREFIX="MVFILE1:"; private val AAD="Moveventory attachment v1".toByteArray() }
}

suspend fun InventoryRepository.exportSnapshot():Snapshot {
    val s=snapshot(); val cipher=attachmentCipher
    var size=com.google.gson.Gson().toJson(s.copy(operations=s.operations.copy(attachments=emptyList()))).toByteArray(Charsets.UTF_8).size.toLong()
    return s.copy(operations=s.operations.copy(attachments=s.operations.attachments.map {
        val safeCipher=requireNotNull(cipher)
        size+=((safeCipher.estimatedPlaintextBytes(it.payload)+2)/3)*4+com.google.gson.Gson().toJson(it.copy(payload="")).toByteArray(Charsets.UTF_8).size+32
        require(size<=Backup.MAX_BYTES-52) { "Backup exceeds the supported size" }
        val bytes=safeCipher.decrypt(it.payload)
        try { it.copy(payload=Base64.encodeToString(bytes,Base64.NO_WRAP)) } finally { bytes.fill(0) }
    },attachmentsEncrypted=false))
}

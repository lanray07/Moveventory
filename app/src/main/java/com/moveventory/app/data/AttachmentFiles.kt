package com.moveventory.app.data

import androidx.room.withTransaction

object AttachmentFiles {
    fun matches(bytes:ByteArray,mime:String):Boolean {
        if(bytes.isEmpty() || bytes.size>AttachmentCipher.MAX_FILE_BYTES) return false
        fun starts(vararg signature:Int)=bytes.size>=signature.size && signature.indices.all { (bytes[it].toInt() and 255)==signature[it] }
        return when(mime) {
            "application/pdf"->starts(37,80,68,70,45)
            "image/jpeg"->starts(255,216,255)
            "image/png"->starts(137,80,78,71,13,10,26,10)
            "image/webp"->bytes.size>=12 && String(bytes,0,4,Charsets.US_ASCII)=="RIFF" && String(bytes,8,4,Charsets.US_ASCII)=="WEBP"
            else->false
        }
    }
}
suspend fun InventoryRepository.addAttachment(projectId:String,boxId:String?,name:String,mime:String,bytes:ByteArray)=database.withTransaction {
    require(dao.allProjects().any { it.id==projectId }); require(boxId==null || dao.boxById(boxId)?.projectId==projectId)
    require(name.isNotBlank() && AttachmentFiles.matches(bytes,mime))
    val cipher=requireNotNull(attachmentCipher); val payload=cipher.encrypt(bytes)
    val value=Attachment(projectId=projectId,boxId=boxId,name=name.take(160),mime=mime,payload=payload)
    try { database.operations().attachment(value); value }
    catch(error:Exception) { cipher.delete(payload); throw error }
}

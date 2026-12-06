package com.moveventory.app.data

import android.content.*
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.moveventory.app.domain.BoxQr
import kotlinx.coroutines.runBlocking
import java.io.FileNotFoundException
import java.util.concurrent.ConcurrentHashMap

class AttachmentProvider:ContentProvider() {
    override fun onCreate()=true
    private fun record(uri:Uri):Attachment {
        val grant=grants[uri.lastPathSegment] ?: throw FileNotFoundException()
        if(grant.second<System.currentTimeMillis()) { grants.remove(uri.lastPathSegment); throw FileNotFoundException() }
        val db=InventoryDatabase.open(requireNotNull(context))
        return try { runBlocking { db.operations().attachments().find { it.id==grant.first } } ?: throw FileNotFoundException() } finally { db.close() }
    }
    override fun getType(uri:Uri)=record(uri).mime
    override fun query(uri:Uri,projection:Array<out String>?,selection:String?,selectionArgs:Array<out String>?,sortOrder:String?):Cursor {
        val a=record(uri); val columns=projection ?: arrayOf(OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE)
        val bytes=AttachmentCipher(requireNotNull(context)).decrypt(a.payload)
        return try { MatrixCursor(columns).apply { addRow(columns.map { when(it) { OpenableColumns.DISPLAY_NAME->a.name; OpenableColumns.SIZE->bytes.size; else->null } }) } } finally { bytes.fill(0) }
    }
    override fun openFile(uri:Uri,mode:String):ParcelFileDescriptor {
        if(mode!="r") throw FileNotFoundException()
        val bytes=AttachmentCipher(requireNotNull(context)).decrypt(record(uri).payload); val pipe=ParcelFileDescriptor.createPipe()
        Thread { try { ParcelFileDescriptor.AutoCloseOutputStream(pipe[1]).use { it.write(bytes) } } catch(_:Exception) {} finally { bytes.fill(0) } }.start()
        return pipe[0]
    }
    override fun insert(uri:Uri,values:ContentValues?):Uri?=throw UnsupportedOperationException()
    override fun delete(uri:Uri,selection:String?,selectionArgs:Array<out String>?):Int=throw UnsupportedOperationException()
    override fun update(uri:Uri,values:ContentValues?,selection:String?,selectionArgs:Array<out String>?):Int=throw UnsupportedOperationException()
    companion object {
        private val grants=ConcurrentHashMap<String,Pair<String,Long>>()
        fun revoke(id:String) { grants.entries.removeIf { it.value.first==id } }
        fun revokeAll() { grants.clear() }
        fun uri(context:Context,id:String):Uri {
            grants.entries.removeIf { it.value.second<System.currentTimeMillis() }
            val token=BoxQr.newId(); grants[token]=id to System.currentTimeMillis()+300000
            return Uri.Builder().scheme("content").authority(context.packageName+".attachments").appendPath(token).build()
        }
    }
}

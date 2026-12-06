package com.moveventory.app

import android.graphics.*
import java.io.File

object PhotoTools {
    fun decode(file:File):Bitmap {
        require(file.length() in 1..32L*1024*1024)
        val bounds=BitmapFactory.Options().apply { inJustDecodeBounds=true }; BitmapFactory.decodeFile(file.path,bounds)
        require(bounds.outWidth>0 && bounds.outHeight>0)
        var sample=1
        while(maxOf(bounds.outWidth,bounds.outHeight)/sample>2048) sample*=2
        return requireNotNull(BitmapFactory.decodeFile(file.path,BitmapFactory.Options().apply { inSampleSize=sample }))
    }
    fun rotate(bitmap:Bitmap)=Bitmap.createBitmap(bitmap,0,0,bitmap.width,bitmap.height,Matrix().apply { postRotate(90f) },true)
    fun crop(bitmap:Bitmap):Bitmap { val size=minOf(bitmap.width,bitmap.height); return Bitmap.createBitmap(bitmap,(bitmap.width-size)/2,(bitmap.height-size)/2,size,size) }
    fun jpeg(bitmap:Bitmap):ByteArray=java.io.ByteArrayOutputStream().use { output->check(bitmap.compress(Bitmap.CompressFormat.JPEG,88,output)); output.toByteArray().also { require(it.size<=com.moveventory.app.data.AttachmentCipher.MAX_FILE_BYTES) } }
}

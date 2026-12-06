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
        val decoded=requireNotNull(BitmapFactory.decodeFile(file.path,BitmapFactory.Options().apply { inSampleSize=sample }))
        val orientation=runCatching { android.media.ExifInterface(file.path).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION,1) }.getOrDefault(1)
        val oriented=orient(decoded,orientation)
        if(oriented!==decoded) decoded.recycle()
        return oriented
    }
    /** All eight EXIF orientations, including mirrored camera images. */
    fun orient(bitmap:Bitmap,orientation:Int):Bitmap {
        val transform=when(orientation) {
            2->floatArrayOf(-1f,0f,0f,0f,1f,0f,0f,0f,1f)
            3->floatArrayOf(-1f,0f,0f,0f,-1f,0f,0f,0f,1f)
            4->floatArrayOf(1f,0f,0f,0f,-1f,0f,0f,0f,1f)
            5->floatArrayOf(0f,1f,0f,1f,0f,0f,0f,0f,1f)
            6->floatArrayOf(0f,-1f,0f,1f,0f,0f,0f,0f,1f)
            7->floatArrayOf(0f,-1f,0f,-1f,0f,0f,0f,0f,1f)
            8->floatArrayOf(0f,1f,0f,-1f,0f,0f,0f,0f,1f)
            else->return bitmap
        }
        return Bitmap.createBitmap(bitmap,0,0,bitmap.width,bitmap.height,Matrix().apply { setValues(transform) },false)
    }
    fun rotate(bitmap:Bitmap)=Bitmap.createBitmap(bitmap,0,0,bitmap.width,bitmap.height,Matrix().apply { postRotate(90f) },true)
    fun crop(bitmap:Bitmap):Bitmap { val size=minOf(bitmap.width,bitmap.height); return Bitmap.createBitmap(bitmap,(bitmap.width-size)/2,(bitmap.height-size)/2,size,size) }
    fun jpeg(bitmap:Bitmap):ByteArray=java.io.ByteArrayOutputStream().use { output->check(bitmap.compress(Bitmap.CompressFormat.JPEG,88,output)); output.toByteArray().also { require(it.size<=com.moveventory.app.data.AttachmentCipher.MAX_FILE_BYTES) } }
}

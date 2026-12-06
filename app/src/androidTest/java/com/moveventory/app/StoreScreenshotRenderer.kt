package com.moveventory.app

import android.graphics.*
import android.text.*
import java.io.File

/** Composes a real, unmodified UI still with native-script headline typography. */
object StoreScreenshotRenderer {
    fun render(source:Bitmap,headline:String,file:File,rightToLeft:Boolean=false,crop:Rect=Rect(0,0,source.width,source.height)) {
        val width=source.width; val height=source.height; val wide=width>height
        val bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
        try {
            val canvas=Canvas(bitmap); canvas.drawColor(Color.rgb(23,56,74))
            val margin=if(wide) 80f else 60f
            val paint=TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color=Color.rgb(250,248,243); textSize=if(wide) 32f else 30f; typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL); letterSpacing=0.10f }
            canvas.drawText("MOVEVENTORY",margin,54f,paint)
            paint.letterSpacing=0f; paint.textSize=if(wide) 64f else 56f; paint.typeface=Typeface.create("sans-serif",Typeface.BOLD)
            fun layout()=StaticLayout.Builder.obtain(headline,0,headline.length,paint,(width-2*margin).toInt())
                .setTextDirection(if(rightToLeft) TextDirectionHeuristics.RTL else TextDirectionHeuristics.FIRSTSTRONG_LTR).setIncludePad(true).setLineSpacing(0f,1.05f).build()
            var text=layout()
            while(text.lineCount>2 && paint.textSize>28f) { paint.textSize-=2f; text=layout() }
            check(text.lineCount<=2)
            canvas.save(); canvas.translate(margin,88f); text.draw(canvas); canvas.restore()
            val top=maxOf(if(wide) 220f else 250f,100f+text.height)
            val area=RectF(margin,top,width-margin,height-48f)
            require(crop.left>=0 && crop.top>=0 && crop.right<=source.width && crop.bottom<=source.height && crop.width()>0 && crop.height()>0)
            val scale=minOf(area.width()/crop.width(),area.height()/crop.height())
            val target=RectF(area.centerX()-crop.width()*scale/2,area.top,area.centerX()+crop.width()*scale/2,area.top+crop.height()*scale)
            paint.color=Color.rgb(240,225,203); canvas.drawRect(target.left-3,target.top-3,target.right+3,target.bottom+3,paint)
            canvas.drawBitmap(source,crop,target,Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            file.parentFile!!.mkdirs(); file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
            File(file.parentFile,file.nameWithoutExtension+".json").writeText(com.google.gson.Gson().toJson(mapOf("left" to crop.left,"top" to crop.top,"right" to crop.right,"bottom" to crop.bottom,"source_width" to source.width,"source_height" to source.height)))
        } finally { bitmap.recycle() }
    }
    @Suppress("DEPRECATION")
    fun contentBounds(width:Int,height:Int,insets:android.view.WindowInsets?):Rect {
        if(insets==null) return Rect(0,0,width,height)
        val bounds=if(android.os.Build.VERSION.SDK_INT>=30) {
            val edges=insets.getInsets(android.view.WindowInsets.Type.systemBars()); Rect(edges.left,edges.top,width-edges.right,height-edges.bottom)
        } else Rect(insets.systemWindowInsetLeft,insets.systemWindowInsetTop,width-insets.systemWindowInsetRight,height-insets.systemWindowInsetBottom)
        return if(bounds.width()>0 && bounds.height()>0) bounds else Rect(0,0,width,height)
    }
}

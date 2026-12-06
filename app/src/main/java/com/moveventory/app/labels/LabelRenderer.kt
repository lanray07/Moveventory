package com.moveventory.app.labels

import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.moveventory.app.data.Box
import com.moveventory.app.domain.BoxQr
import com.moveventory.app.domain.LabelLayout
import java.io.OutputStream
import kotlin.math.roundToInt

data class LabelCopy(val destination: String, val fragile: String, val heavy: String, val openFirst: String,
    val privateRecord: String, val contents: String,val paperMismatch:String="Choose the same paper size as the label preview.",val printFailed:String="Unable to print. Export the PDF instead.")
data class LabelOptions(val branding: Boolean = true, val includeContents: Boolean = false,
    val includeNotes: Boolean = false, val roomColour: Boolean = true)
data class LabelRecord(val box: Box, val summary: String = "")

object LabelRenderer {
    private const val PT_PER_MM = 72f / 25.4f
    private val ink = Color.rgb(23, 56, 74)
    private val teal = Color.rgb(37, 112, 98)
    fun qrMatrix(id: String) = QRCodeWriter().encode(BoxQr.create(id), BarcodeFormat.QR_CODE, 0, 0,
        mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 4))

    fun qrBitmap(id: String, minimumPixels: Int = 600): Bitmap {
        val matrix = qrMatrix(id)
        val scale = maxOf(1, (minimumPixels + matrix.width - 1) / matrix.width)
        return Bitmap.createBitmap(matrix.width * scale, matrix.height * scale, Bitmap.Config.ARGB_8888).also { bitmap ->
            val canvas = Canvas(bitmap); canvas.drawColor(Color.WHITE)
            val paint = Paint().apply { color = Color.BLACK; isAntiAlias = false }
            for (y in 0 until matrix.height) for (x in 0 until matrix.width) if (matrix[x, y])
                canvas.drawRect((x * scale).toFloat(), (y * scale).toFloat(), ((x + 1) * scale).toFloat(), ((y + 1) * scale).toFloat(), paint)
        }
    }
    private fun text(canvas: Canvas, value: String, x: Float, y: Float, width: Float, size: Float,
        bold: Boolean = false, maxLines: Int = 1, colour: Int = ink): Float {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colour; textSize = size; typeface = if (bold) Typeface.create("sans-serif", Typeface.BOLD) else Typeface.create("sans-serif", Typeface.NORMAL)
        }
        val layout = StaticLayout.Builder.obtain(value, 0, value.length, paint, width.toInt().coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).setMaxLines(maxLines)
            .setEllipsize(android.text.TextUtils.TruncateAt.END).build()
        canvas.save(); canvas.translate(x, y); layout.draw(canvas); canvas.restore()
        return layout.height.toFloat()
    }
    private fun draw(canvas: Canvas, record: LabelRecord, widthMm: Float, heightMm: Float, options: LabelOptions, copy: LabelCopy) {
        val w = widthMm * PT_PER_MM; val h = heightMm * PT_PER_MM
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.WHITE)
        paint.color = if (options.roomColour) teal else ink
        canvas.drawRect(0f, 0f, w, 5f, paint)
        val pad = 12f; val contentW = w - 2 * pad
        var y = 14f
        if (options.branding) { text(canvas, "MOVEVENTORY", pad, y, contentW, 8f, true); y += 18f }
        text(canvas, record.box.code, pad, y, contentW, 25f, true); y += 34f
        y += text(canvas, record.box.name, pad, y, contentW, 12f, true, 2) + 10f
        text(canvas, copy.destination, pad, y, contentW, 7f, colour = Color.DKGRAY); y += 11f
        y += text(canvas, record.box.destination.ifBlank { "—" }, pad, y, contentW, 12f, true, 2) + 8f
        val flags = listOfNotNull(if (record.box.fragile) copy.fragile else null, if (record.box.heavy) copy.heavy else null,
            if (record.box.openFirst) copy.openFirst else null).joinToString(" · ")
        if (flags.isNotBlank()) { y += text(canvas, flags, pad, y, contentW, 8f, true, 2) + 6f }
        val footerHeight = 20f
        val summaryHeight = (if (options.includeContents) 26f else 0f) + (if (options.includeNotes) 26f else 0f)
        val qrSize = minOf(110f, contentW, h - y - footerHeight - summaryHeight)
        require(qrSize >= 72f) { "The selected label is too small for its text. Choose a larger label." }
        val left = (w - qrSize) / 2f
        val matrix = qrMatrix(record.box.id); val module = qrSize / matrix.width
        paint.color = Color.BLACK; paint.isAntiAlias = false
        for (row in 0 until matrix.height) for (col in 0 until matrix.width) if (matrix[col, row])
            canvas.drawRect(left + col * module, y + row * module, left + (col + 1) * module, y + (row + 1) * module, paint)
        y += qrSize + 5f
        if (options.includeContents) y += text(canvas, "${copy.contents}: ${record.summary}", pad, y, contentW, 7f, maxLines = 2) + 3f
        if (options.includeNotes) y += text(canvas, record.box.notes, pad, y, contentW, 7f, maxLines = 2) + 3f
        text(canvas, copy.privateRecord, pad, h - 13f, contentW, 6f, colour = Color.DKGRAY)
    }

    fun labelBitmap(record: LabelRecord, layout: LabelLayout, options: LabelOptions, copy: LabelCopy, dpi: Int = 200): Bitmap {
        val scale = dpi / 72f
        val bitmap = Bitmap.createBitmap((layout.labelWidthMm * PT_PER_MM * scale).toInt(),
            (layout.labelHeightMm * PT_PER_MM * scale).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap); canvas.scale(scale, scale)
        draw(canvas, record, layout.labelWidthMm, layout.labelHeightMm, options, copy)
        return bitmap
    }

    fun pdf(records: List<LabelRecord>, layout: LabelLayout, options: LabelOptions, copy: LabelCopy,
        output: OutputStream, includedPages: Set<Int>? = null, cancelled: () -> Boolean = { false }) {
        require(records.isNotEmpty())
        val doc = PdfDocument()
        try {
            for (pageIndex in 0 until layout.pageCount(records.size)) {
                if (cancelled()) throw java.util.concurrent.CancellationException()
                if (includedPages != null && pageIndex !in includedPages) continue
                val page = doc.startPage(PdfDocument.PageInfo.Builder((layout.paperWidthMm * PT_PER_MM).roundToInt(),
                    (layout.paperHeightMm * PT_PER_MM).roundToInt(), pageIndex + 1).create())
                val canvas = page.canvas
                for (slot in 0 until layout.capacity) {
                    val i = pageIndex * layout.capacity + slot - layout.startSlot
                    if (i !in records.indices) continue
                    canvas.save()
                    canvas.translate((layout.marginMm + slot % layout.columns * (layout.labelWidthMm + layout.gapMm)) * PT_PER_MM,
                        (layout.marginMm + slot / layout.columns * (layout.labelHeightMm + layout.gapMm)) * PT_PER_MM)
                    canvas.clipRect(0f, 0f, layout.labelWidthMm * PT_PER_MM, layout.labelHeightMm * PT_PER_MM)
                    draw(canvas, records[i], layout.labelWidthMm, layout.labelHeightMm, options, copy)
                    canvas.restore()
                }
                doc.finishPage(page)
            }
            doc.writeTo(output)
        } finally { doc.close() }
    }
}

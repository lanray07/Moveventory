package com.moveventory.app

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import com.moveventory.app.data.Box
import com.moveventory.app.domain.BoxQr
import com.moveventory.app.domain.LabelLayout
import com.moveventory.app.labels.*
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.CancellationException
import kotlin.math.roundToInt

class LabelPrintOutputInstrumentedTest {
    private val copy = LabelCopy("DELIVER TO", "FRAGILE", "HEAVY", "OPEN FIRST", "Private local record", "Contents")
    private val records = (1..9).map { LabelRecord(Box(projectId = "print-proof", code = "QA-%03d".format(it), name = "Print check $it", destination = "Test room"), "EXCLUDED PRIVATE CONTENTS") }

    private fun decode(bitmap: Bitmap): String {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        // Simulate monochrome output, rather than decoding the colour preview.
        for (i in pixels.indices) {
            val c = pixels[i]
            pixels[i] = if ((Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000 < 170) Color.BLACK else Color.WHITE
        }
        return MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(bitmap.width, bitmap.height, pixels)))).text
    }

    @Test fun selectedPdfPageContainsOnlyRequestedLabelsAndDecodesAt150And300Dpi() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.cacheDir, "selected-label-print-test.pdf")
        try {
            file.outputStream().use { LabelRenderer.pdf(records, LabelLayout(), LabelOptions(), copy, it, setOf(1)) }
            PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)).use { pdf ->
                assertEquals(1, pdf.pageCount)
                pdf.openPage(0).use { page ->
                    for (dpi in listOf(150, 300)) {
                        val scale = dpi / 72f
                        val bitmap = Bitmap.createBitmap((page.width * scale).roundToInt(), (page.height * scale).roundToInt(), Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        try {
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                            val mm = dpi / 25.4f
                            for (slot in 0..3) {
                                val crop = Bitmap.createBitmap(bitmap, ((10 + slot % 2 * 98) * mm).toInt(), ((10 + slot / 2 * 134) * mm).toInt(), (92 * mm).toInt(), (128 * mm).toInt())
                                try { assertEquals(BoxQr.create(records[4 + slot].box.id), decode(crop)) } finally { crop.recycle() }
                            }
                        } finally { bitmap.recycle() }
                    }
                }
            }
        } finally { file.delete() }
    }

    @Test fun cancellationNeverReturnsAPartialPrintableDocument() {
        val bytes = ByteArrayOutputStream()
        var checks = 0
        assertThrows(CancellationException::class.java) {
            LabelRenderer.pdf(records, LabelLayout(), LabelOptions(), copy, bytes, cancelled = { ++checks > 1 })
        }
        assertEquals("A cancelled batch must not emit a partial PDF", 0, bytes.size())
    }
}

package com.moveventory.app

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import com.moveventory.app.reports.*
import org.junit.Test
import org.junit.Assert.*
import java.io.File

class ReportInstrumentedTest {
    @Test fun longAndMultilingualReportPaginatesIntoRenderablePdf() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val folder=File(context.getExternalFilesDir(null),"validation/reports").apply { mkdirs() }
        val report=MovingReport("Moving inventory · نقل المنزل · 引っ越し", "Fictional household", "2026-12-06", "User-recorded data. Private notes excluded.",
            (1..80).map { "KIT-${it.toString().padStart(3,'0')} · Kitchen belongings" to "4 × Mugs · Kitchen · Delivered · أدوات المطبخ · 台所用品" })
        val file=File(folder,"Moving-inventory.pdf"); file.outputStream().use { MovingReports.pdf(report,it) }
        PdfRenderer(ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY)).use { pdf->
            assertTrue(pdf.pageCount>3)
            for(index in 0 until pdf.pageCount) pdf.openPage(index).use { page->
                assertEquals(595,page.width); assertEquals(842,page.height)
                val bitmap=android.graphics.Bitmap.createBitmap(page.width,page.height,android.graphics.Bitmap.Config.ARGB_8888)
                try { page.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY) } finally { bitmap.recycle() }
            }
        }
    }
}

package com.moveventory.app.labels

import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.*
import com.moveventory.app.domain.LabelLayout
import java.io.FileOutputStream
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class LabelPrintAdapter(private val records: List<LabelRecord>, private val layout: LabelLayout,
    private val options: LabelOptions, private val copy: LabelCopy) : PrintDocumentAdapter() {
    private val worker=Executors.newSingleThreadExecutor()
    private val main=android.os.Handler(android.os.Looper.getMainLooper())
    private val finished=AtomicBoolean(false)
    override fun onLayout(oldAttributes: PrintAttributes?, newAttributes: PrintAttributes, cancellationSignal: CancellationSignal,
        callback: LayoutResultCallback, extras: Bundle?) {
        if (cancellationSignal.isCanceled) { callback.onLayoutCancelled(); return }
        val media = newAttributes.mediaSize
        if (media != null) {
            val w = media.widthMils * 0.0254f; val h = media.heightMils * 0.0254f
            if (kotlin.math.abs(w - layout.paperWidthMm) > 2 || kotlin.math.abs(h - layout.paperHeightMm) > 2) {
                callback.onLayoutFailed(copy.paperMismatch); return
            }
        }
        callback.onLayoutFinished(PrintDocumentInfo.Builder("Moveventory-labels.pdf").setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(layout.pageCount(records.size)).build(), oldAttributes != newAttributes)
    }
    override fun onWrite(pages: Array<out PageRange>, destination: ParcelFileDescriptor, cancellationSignal: CancellationSignal,
        callback: WriteResultCallback) {
        worker.execute { try {
            val selected = (0 until layout.pageCount(records.size)).filter { n -> pages.any { n in it.start..it.end } }.toSet()
            FileOutputStream(destination.fileDescriptor).use { LabelRenderer.pdf(records, layout, options, copy, it, selected) { cancellationSignal.isCanceled || finished.get() || Thread.currentThread().isInterrupted } }
            main.post { if(!finished.get()) { if(cancellationSignal.isCanceled) callback.onWriteCancelled() else callback.onWriteFinished(pages) } }
        } catch (_: java.util.concurrent.CancellationException) { main.post { if(!finished.get()) callback.onWriteCancelled() } }
        catch (_: Exception) { main.post { if(!finished.get()) callback.onWriteFailed(copy.printFailed) } }
        }
    }
    override fun onFinish() { finished.set(true); worker.shutdownNow() }
}

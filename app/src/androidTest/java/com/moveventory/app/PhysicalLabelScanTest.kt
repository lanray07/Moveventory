package com.moveventory.app

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import com.moveventory.app.data.*
import com.moveventory.app.domain.BoxQr
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

// Human-assisted optical test, never enabled by ordinary CI/device runs.
// The asset is the same one-page A4 proof sent to the Epson, with fictional data.
class PhysicalLabelScanTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun printedSheetOpensAllFourMatchingBoxesThroughCamera() {
        assumeTrue(BuildConfig.DEBUG && InstrumentationRegistry.getArguments().getString("manual_print_scan") == "true")
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val model = ViewModelProvider(rule.activity)[AppViewModel::class.java]
        val originalProject = model.selectedProject.value
        val project = Project(name = "Temporary Epson optical QR check")
        val codes = listOf("KIT-001", "LIV-001", "BED-001", "OFF-001")
        val names = listOf("Kitchen appliances", "Living room essentials", "Bedroom linens", "Office cables")
        val file = File(context.cacheDir, "physical-a4-proof.pdf")
        instrumentation.context.assets.open("printed-a4-proof.pdf").use { input -> file.outputStream().use { input.copyTo(it) } }
        val ids = mutableListOf<String>()
        PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)).use { pdf ->
            pdf.openPage(0).use { page ->
                val bitmap = Bitmap.createBitmap(page.width * 3, page.height * 3, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(Color.WHITE)
                try {
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                    val mm = 72f / 25.4f * 3
                    repeat(4) { slot ->
                        val crop = Bitmap.createBitmap(bitmap, ((10 + slot % 2 * 98) * mm).toInt(), ((10 + slot / 2 * 134) * mm).toInt(), (92 * mm).toInt(), (128 * mm).toInt())
                        try {
                            val pixels = IntArray(crop.width * crop.height)
                            crop.getPixels(pixels, 0, crop.width, 0, 0, crop.width, crop.height)
                            val payload = MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(crop.width, crop.height, pixels)))).text
                            ids += requireNotNull(BoxQr.parse(payload))
                        } finally { crop.recycle() }
                    }
                } finally { bitmap.recycle() }
            }
        }
        var created = false
        try {
            rule.runOnUiThread { premiumFeatureFixture(model) }
            runBlocking {
                require(ids.all { model.repository.dao.boxById(it) == null }) { "Proof IDs already exist; preserve existing records." }
                model.repository.saveProject(project); created = true
                ids.forEachIndexed { i, id -> model.repository.saveBox(Box(id = id, projectId = project.id, code = codes[i], name = names[i]), new = true) }
            }
            rule.runOnUiThread { model.selectedProject.value = project.id; model.openedBox.value = null; model.scanIssue.value = false }
            rule.waitUntil(15_000) { model.project.value?.id == project.id && rule.activity.lifecycle.currentState == Lifecycle.State.RESUMED }
            val output = File(context.getExternalFilesDir(null), "validation").apply { mkdirs() }
            val progress = File(output, "physical-label-scan-progress.json")
            val scanned = linkedSetOf<String>()
            progress.writeText("""{"status":"READY","scanned_codes":[]}""")
            val autoReopen = InstrumentationRegistry.getArguments().getString("auto_reopen_scanner") == "true"
            var lastLaunch = android.os.SystemClock.uptimeMillis()
            rule.runOnUiThread { rule.activity.scan() }
            // Accept any order and record progress while the owner uses the QR
            // control again after each result. No synthetic scan is injected.
            rule.waitUntil(300_000) {
                val index = ids.indexOf(model.openedBox.value)
                if (index >= 0 && rule.activity.lifecycle.currentState == Lifecycle.State.RESUMED && scanned.add(codes[index])) {
                    progress.writeText("""{"status":"SCANNING","scanned_codes":${com.google.gson.Gson().toJson(scanned)}}""")
                }
                if (autoReopen && scanned.size < codes.size && rule.activity.lifecycle.currentState == Lifecycle.State.RESUMED &&
                    android.os.SystemClock.uptimeMillis() - lastLaunch > 1500) {
                    lastLaunch = android.os.SystemClock.uptimeMillis()
                    rule.runOnUiThread { rule.activity.scan() }
                }
                scanned.size == codes.size
            }
            assertFalse(model.scanIssue.value)
            File(output, "physical-label-scan.json").writeText("""{"status":"PASS","source":"Fire tablet camera and physically printed Epson A4 proof","codes":["KIT-001","LIV-001","BED-001","OFF-001"],"synthetic_scan_injected":false,"premium_source":"androidTest-only fixture, not purchasing evidence","scale_measurement_confirmed":false}""")
        } finally {
            runBlocking { if (created) model.repository.deleteProject(project.id) }
            rule.runOnUiThread { model.openedBox.value = null; model.selectedProject.value = originalProject; model.billing.clearLocal() }
            file.delete()
        }
    }
}

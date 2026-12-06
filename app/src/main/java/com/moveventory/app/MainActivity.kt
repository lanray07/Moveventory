package com.moveventory.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.speech.*
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.moveventory.app.data.Backup
import com.moveventory.app.data.Snapshot
import com.moveventory.app.domain.LabelLayout
import com.moveventory.app.labels.*
import java.util.Locale
import androidx.compose.runtime.*

data class ExportRequest(val records: List<LabelRecord>, val layout: LabelLayout, val options: LabelOptions, val copy: LabelCopy)

class MainActivity : ComponentActivity() {
    private val model: AppViewModel by viewModels()
    private var pendingExport: ExportRequest? = null
    private var password: CharArray? = null
    var restorePreview by mutableStateOf<Snapshot?>(null)
    var transcript by mutableStateOf<String?>(null)
    var listening by mutableStateOf(false)
    var voiceUnavailable by mutableStateOf(false)
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val scanner = registerForActivityResult(ScanContract()) { result -> result.contents?.let { model.resolveScan(it) } }
    private val pdfExport = registerForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val request = pendingExport; pendingExport = null
        if (uri != null && request != null) model.run {
            requireNotNull(contentResolver.openOutputStream(uri)).use { LabelRenderer.pdf(request.records, request.layout, request.options, request.copy, it) }
        }
    }
    private val pngExport = registerForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val request = pendingExport; pendingExport = null
        if (uri != null && request != null) model.run {
            val image = LabelRenderer.labelBitmap(request.records.first(), request.layout, request.options, request.copy, 300)
            try { requireNotNull(contentResolver.openOutputStream(uri)).use { check(image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)) } }
            finally { image.recycle() }
        }
    }
    private val backupExport = registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val pass = password; password = null
        if (uri != null && pass != null) model.run {
            try { val bytes = Backup.encrypt(model.repository.snapshot(), pass)
                requireNotNull(contentResolver.openOutputStream(uri)).use { it.write(bytes) }
            } finally { pass.fill('\u0000') }
        } else pass?.fill('\u0000')
    }
    private val backupImport = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val pass = password; password = null
        if (uri != null && pass != null) model.run {
            try {
                val bytes = requireNotNull(contentResolver.openInputStream(uri)).use { it.readBytesLimited(30 * 1024 * 1024) }
                val restored = Backup.decrypt(bytes, pass)
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { restorePreview = restored }
            } finally { pass.fill('\u0000') }
        } else pass?.fill('\u0000')
    }
    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) listen() else voiceUnavailable = true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this) { ttsReady = it == TextToSpeech.SUCCESS }
        setContent { MoveventoryApp(model, this) }
    }
    fun scan() {
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) { model.scanIssue.value = true; return }
        try { scanner.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setOrientationLocked(false).setBeepEnabled(false)
            .setPrompt(getString(R.string.scan_prompt))) } catch (_: Exception) { model.scanIssue.value = true }
    }
    fun export(request: ExportRequest, png: Boolean) {
        pendingExport = request
        try { if (png) pngExport.launch("Moveventory-${request.records.first().box.code}.png") else pdfExport.launch("Moveventory-labels.pdf") }
        catch (_: Exception) { pendingExport = null; model.error.value = true }
    }
    fun printLabels(request: ExportRequest) {
        try {
            val manager = getSystemService(PRINT_SERVICE) as? PrintManager ?: throw IllegalStateException()
            val media = PrintAttributes.MediaSize("MV_CUSTOM", "Moveventory", (request.layout.paperWidthMm / 0.0254f).toInt(),
                (request.layout.paperHeightMm / 0.0254f).toInt())
            manager.print("Moveventory labels", LabelPrintAdapter(request.records, request.layout, request.options, request.copy),
                PrintAttributes.Builder().setMediaSize(media).setMinMargins(PrintAttributes.Margins.NO_MARGINS).build())
        } catch (_: Exception) { model.error.value = true }
    }
    fun backup(pass: String, restore: Boolean) {
        password?.fill('\u0000'); password = pass.toCharArray()
        try { if (restore) backupImport.launch(arrayOf("application/octet-stream", "*/*")) else backupExport.launch("Moveventory.mvbackup") }
        catch (_: Exception) { password?.fill('\u0000'); password = null; model.error.value = true }
    }
    fun voice() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { voiceUnavailable = true; return }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) micPermission.launch(Manifest.permission.RECORD_AUDIO)
        else listen()
    }
    private fun listen() {
        recognizer?.destroy()
        try {
            recognizer = SpeechRecognizer.createSpeechRecognizer(this)
            recognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { listening = true }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { listening = false }
                override fun onError(error: Int) { listening = false; voiceUnavailable = true }
                override fun onResults(results: Bundle?) { listening = false; transcript = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val locale = model.settings.value.locale.ifBlank { Locale.getDefault().toLanguageTag() }
            recognizer?.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale).putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1))
        } catch (_: Exception) { listening = false; voiceUnavailable = true }
    }
    fun cancelVoice() { recognizer?.cancel(); listening = false }
    fun speak(text: String) {
        if (!ttsReady) { voiceUnavailable = true; return }
        val locale = Locale.forLanguageTag(model.settings.value.locale.ifBlank { Locale.getDefault().toLanguageTag() })
        val supported = tts?.setLanguage(locale) ?: TextToSpeech.LANG_NOT_SUPPORTED
        if (supported < 0) voiceUnavailable = true else tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "box-details")
    }
    override fun onStop() { super.onStop(); recognizer?.cancel(); listening = false; tts?.stop() }
    override fun onDestroy() { recognizer?.destroy(); tts?.shutdown(); password?.fill('\u0000'); super.onDestroy() }
}

private fun java.io.InputStream.readBytesLimited(limit: Int): ByteArray {
    val output = java.io.ByteArrayOutputStream(); val buffer = ByteArray(8192)
    while (true) { val n = read(buffer); if (n < 0) break; require(output.size() + n <= limit); output.write(buffer, 0, n) }
    return output.toByteArray()
}

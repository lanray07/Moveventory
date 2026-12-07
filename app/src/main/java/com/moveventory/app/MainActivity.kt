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
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.moveventory.app.data.Backup
import com.moveventory.app.data.Snapshot
import com.moveventory.app.data.*
import com.moveventory.app.domain.LabelLayout
import com.moveventory.app.labels.*
import com.moveventory.app.reports.*
import java.util.Locale
import androidx.compose.runtime.*

data class ExportRequest(val records: List<LabelRecord>, val layout: LabelLayout, val options: LabelOptions, val copy: LabelCopy)

class MainActivity : ComponentActivity() {
    private val model: AppViewModel by viewModels()
    private var pendingExport: ExportRequest? = null
    private var attachmentProject:String?=null
    private var attachmentBox:String?=null
    private var replacingAttachment:String?=null
    private var exportingAttachment:String?=null
    private var csvProject:String?=null
    private var pendingReport:MovingReport?=null
    private var password: CharArray? = null
    var restorePreview by mutableStateOf<Snapshot?>(null)
    var transcript by mutableStateOf<String?>(null)
    var listening by mutableStateOf(false)
    var voiceUnavailable by mutableStateOf(false)
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    var unlocked by mutableStateOf(false)
    var settingsLoaded by mutableStateOf(false)
    private var lockRequired=false
    fun setAppLock(enabled:Boolean) {
        if(enabled && !lockAvailable()) { model.error.value=true; return }
        lockRequired=enabled
        model.setting("app_lock",enabled)
    }
    private val deviceUnlock=registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result->unlocked=result.resultCode==RESULT_OK }
    fun lockAvailable()=(getSystemService(KEYGUARD_SERVICE) as android.app.KeyguardManager).isDeviceSecure
    fun openLockSettings() {
        try { startActivity(Intent(android.provider.Settings.ACTION_SECURITY_SETTINGS)) } catch (_:Exception) { model.error.value=true }
    }
    private fun localizedText(id:Int):String {
        val locale=model.settings.value.locale
        return if(locale.isBlank()) getString(id) else createConfigurationContext(android.content.res.Configuration(resources.configuration).apply { setLocale(Locale.forLanguageTag(locale)) }).getString(id)
    }
    @Suppress("DEPRECATION")
    fun unlock() {
        val manager=getSystemService(KEYGUARD_SERVICE) as android.app.KeyguardManager
        val intent=manager.createConfirmDeviceCredentialIntent(localizedText(R.string.unlock),localizedText(R.string.app_lock_note))
        if(intent==null) { model.error.value=true; return }
        try { deviceUnlock.launch(intent) } catch (_:Exception) { model.error.value=true }
    }

    private val attachmentImport=registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri->
        val project=attachmentProject; val box=attachmentBox; val replacement=replacingAttachment; attachmentProject=null; attachmentBox=null; replacingAttachment=null
        if(uri!=null && project!=null) model.run {
            val mime=contentResolver.getType(uri) ?: throw IllegalArgumentException()
            val bytes=requireNotNull(contentResolver.openInputStream(uri)).use { it.readBytesLimited(AttachmentCipher.MAX_FILE_BYTES) }
            try {
                require(AttachmentFiles.matches(bytes,mime))
                val name=contentResolver.query(uri,arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),null,null,null)?.use { c->if(c.moveToFirst()) c.getString(0) else null }?.take(160) ?: "attachment"
                if(replacement==null) model.repository.addAttachment(project,box,name,mime,bytes) else model.repository.replaceAttachment(replacement,name,mime,bytes)
            } finally { bytes.fill(0) }
        }
    }
    private var photoProject:String?=null
    private var photoBox:String?=null
    private var captureFile:java.io.File?=null
    var photo by mutableStateOf<android.graphics.Bitmap?>(null)
        private set
    private val cameraPermission=registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted->if(granted) launchPhoto() else model.error.value=true }
    private val cameraCapture=registerForActivityResult(ActivityResultContracts.TakePicture()) { captured->
        val file=captureFile; captureFile=null
        if(captured && file!=null) model.run { try { val bitmap=PhotoTools.decode(file); kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { photo=bitmap } } finally { file.delete() } }
        else file?.delete()
    }
    private val photoImport=registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri->
        if(uri!=null) model.run {
            val file=java.io.File.createTempFile("import-",".image",java.io.File(cacheDir,"condition-capture").apply { mkdirs() })
            try {
                val bytes=requireNotNull(contentResolver.openInputStream(uri)).use { it.readBytesLimited(32*1024*1024) }
                try { file.writeBytes(bytes) } finally { bytes.fill(0) }
                val bitmap=PhotoTools.decode(file); kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { photo=bitmap }
            } finally { file.delete() }
        }
    }
    fun importPhoto(projectId:String,boxId:String?=null) {
        photoProject=projectId; photoBox=boxId
        try { photoImport.launch(arrayOf("image/jpeg","image/png","image/webp")) } catch(_:Exception) { model.error.value=true }
    }
    fun takePhoto(projectId:String,boxId:String?=null) {
        photoProject=projectId; photoBox=boxId
        if(!packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) { model.error.value=true; return }
        if(checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED) launchPhoto() else cameraPermission.launch(Manifest.permission.CAMERA)
    }
    private fun launchPhoto() {
        try {
            val folder=java.io.File(cacheDir,"condition-capture").apply { mkdirs() }
            captureFile?.delete(); val file=java.io.File.createTempFile("photo-",".jpg",folder); captureFile=file
            cameraCapture.launch(androidx.core.content.FileProvider.getUriForFile(this,packageName+".capture",file))
        } catch(_:Exception) { captureFile?.delete(); captureFile=null; model.error.value=true }
    }
    fun transformPhoto(crop:Boolean) {
        val old=photo ?: return
        try { val next=if(crop) PhotoTools.crop(old) else PhotoTools.rotate(old); photo=next } catch(_:Exception) { model.error.value=true }
    }
    fun discardPhoto() { photo=null }
    fun retakePhoto() { discardPhoto(); launchPhoto() }
    fun savePhoto(name:String,condition:String) {
        val bitmap=photo ?: return; val project=photoProject ?: return; val box=photoBox
        // Copy before releasing the UI preview; saving/encryption runs off the main thread.
        val copy=bitmap.copy(android.graphics.Bitmap.Config.ARGB_8888,false); discardPhoto()
        model.run { try {
            val bytes=PhotoTools.jpeg(copy)
            try { val saved=model.repository.addAttachment(project,box,name,"image/jpeg",bytes); model.repository.savePlan(AttachmentPlan(saved.id,category="PHOTO",condition=condition)) } finally { bytes.fill(0) }
        } finally { copy.recycle() } }
    }
    private val documentExport=registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri->
        val attachment=exportingAttachment; exportingAttachment=null
        if(uri!=null && attachment!=null) model.run {
            val current=requireNotNull(model.repository.snapshot().operations.attachments.find { it.id==attachment })
            val bytes=requireNotNull(model.repository.attachmentCipher).decrypt(current.payload)
            try { requireNotNull(contentResolver.openOutputStream(uri)).use { it.write(bytes) } } finally { bytes.fill(0) }
        }
    }
    fun exportAttachment(attachment:Attachment) {
        exportingAttachment=attachment.id
        try { documentExport.launch(attachment.name) } catch(_:Exception) { exportingAttachment=null; model.error.value=true }
    }
    private val csvExport=registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri->
        val project=csvProject; csvProject=null
        if(uri!=null && project!=null) model.run { requireNotNull(contentResolver.openOutputStream(uri)).use { InventoryCsv.write(model.repository.snapshot(),project,it) } }
    }
    private val reportPdfExport=registerForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri->
        val report=pendingReport; pendingReport=null
        if(uri!=null && report!=null) model.run { requireNotNull(contentResolver.openOutputStream(uri)).use { MovingReports.pdf(report,it) } }
    }
    private val reportCsvExport=registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri->
        val report=pendingReport; pendingReport=null
        if(uri!=null && report!=null) model.run { requireNotNull(contentResolver.openOutputStream(uri)).use { MovingReports.csv(report,it) } }
    }
    fun exportReport(snapshot:Snapshot,project:Project,kind:ReportKind,privacy:ReportPrivacy,copy:ReportCopy,format:String) {
        if ((kind != ReportKind.INVENTORY || format != "CSV") && !model.billing.isPremium()) { model.showPremium.value = true; return }
        model.run {
            val report=MovingReports.create(snapshot,project,kind,privacy,copy)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                try {
                    if(format=="TEXT") startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,MovingReports.text(report)),null))
                    else { pendingReport=report; if(format=="PDF") reportPdfExport.launch("Moveventory-${kind.name.lowercase(Locale.ROOT)}.pdf") else reportCsvExport.launch("Moveventory-${kind.name.lowercase(Locale.ROOT)}.csv") }
                } catch (_:Exception) { pendingReport=null; model.error.value=true }
            }
        }
    }

    fun importAttachment(projectId:String,boxId:String?=null,replaceId:String?=null) {
        attachmentProject=projectId; attachmentBox=boxId; replacingAttachment=replaceId
        try { attachmentImport.launch(arrayOf("application/pdf","image/jpeg","image/png","image/webp")) }
        catch (_:Exception) { attachmentProject=null; attachmentBox=null; replacingAttachment=null; model.error.value=true }
    }
    fun openAttachment(attachment:Attachment) {
        try { startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(AttachmentProvider.uri(this,attachment.id),attachment.mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }
        catch (_:Exception) { model.error.value=true }
    }
    fun exportInventory(projectId:String) {
        csvProject=projectId
        try { csvExport.launch("Moveventory-inventory.csv") } catch (_:Exception) { csvProject=null; model.error.value=true }
    }

    private var tripScanId:String?=null
    var tripScanReview by mutableStateOf<Triple<String,String,Boolean>?>(null)
    fun scanTrip(tripId:String) { tripScanId=tripId; scan() }
    fun reviewTripCode(tripId:String,code:String) { model.run {
        val s=model.repository.snapshot(); val trip=requireNotNull(s.operations.shipments.find { it.id==tripId })
        val id=com.moveventory.app.domain.BoxQr.parse(code)
        val box=s.boxes.find { it.projectId==trip.projectId && (it.id==id || it.code.equals(code.trim(),true)) }
        val assignment=s.operations.shipmentBoxes.find { it.shipmentId==tripId && it.boxId==box?.id }
        if(box==null || assignment==null) model.scanIssue.value=true
        else tripScanReview=Triple(tripId,box.id,assignment.loadedAt!=null)
    } }
    private val scanner = registerForActivityResult(ScanContract()) { result ->
        val trip=tripScanId; tripScanId=null
        result.contents?.let { if(trip==null) model.resolveScan(it) else reviewTripCode(trip,it) }
    }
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
            try { val bytes = Backup.encrypt(model.repository.exportSnapshot(), pass)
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
    private var reminderGranted:(()->Unit)?=null
    private val notificationPermission=registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted->val callback=reminderGranted; reminderGranted=null; if(granted) callback?.invoke() }
    fun enableReminder(granted:()->Unit) {
        if(android.os.Build.VERSION.SDK_INT<33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED) granted()
        else { reminderGranted=granted; notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        exportingAttachment=savedInstanceState?.getString("document-export"); tripScanId=savedInstanceState?.getString("trip-scan"); csvProject=savedInstanceState?.getString("csv-project")
        photoProject=savedInstanceState?.getString("photo-project"); photoBox=savedInstanceState?.getString("photo-box")
        captureFile=savedInstanceState?.getString("capture-name")?.takeIf { Regex("photo-[a-zA-Z0-9.-]+\\.jpg").matches(it) }?.let { java.io.File(cacheDir,"condition-capture/"+it) }
        java.io.File(cacheDir,"condition-capture").listFiles()?.filter { it!=captureFile && it.lastModified()<System.currentTimeMillis()-60*60*1000L }?.forEach { it.delete() }
        lifecycleScope.launch {
            val settings=preferences.data.first()
            lockRequired=settings[androidx.datastore.preferences.core.booleanPreferencesKey("app_lock")]==true
            unlocked=!lockRequired
            settingsLoaded=true
        }
        attachmentProject=savedInstanceState?.getString("attachment-project"); attachmentBox=savedInstanceState?.getString("attachment-box"); replacingAttachment=savedInstanceState?.getString("attachment-replace")
        tts = TextToSpeech(this) { ttsReady = it == TextToSpeech.SUCCESS }
        model.billing.start()
        setContent { MoveventoryApp(model, this) }
    }
    override fun onSaveInstanceState(outState:Bundle) {
        outState.putString("document-export",exportingAttachment); outState.putString("trip-scan",tripScanId); outState.putString("csv-project",csvProject)
        outState.putString("photo-project",photoProject); outState.putString("photo-box",photoBox); outState.putString("capture-name",captureFile?.name)
        outState.putString("attachment-project",attachmentProject); outState.putString("attachment-box",attachmentBox); outState.putString("attachment-replace",replacingAttachment)
        super.onSaveInstanceState(outState)
    }
    fun scan() {
        if (!model.billing.isPremium()) { model.showPremium.value = true; return }
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) { model.scanIssue.value = true; tripScanId=null; return }
        try { scanner.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setOrientationLocked(false).setBeepEnabled(false)
            .setCaptureActivity(LocalizedCaptureActivity::class.java).setPrompt(localizedText(R.string.scan_prompt))) } catch (_: Exception) { model.scanIssue.value = true }
    }
    fun export(request: ExportRequest, png: Boolean) {
        if (!model.billing.isPremium()) { model.showPremium.value = true; return }
        pendingExport = request
        try { if (png) pngExport.launch("Moveventory-${request.records.first().box.code}.png") else pdfExport.launch("Moveventory-labels.pdf") }
        catch (_: Exception) { pendingExport = null; model.error.value = true }
    }
    fun printLabels(request: ExportRequest) {
        if (!model.billing.isPremium()) { model.showPremium.value = true; return }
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
        if (supported < 0) voiceUnavailable = true else {
            val parts=speechChunks(text,minOf(3500,TextToSpeech.getMaxSpeechInputLength()-1))
            for((index,part) in parts.withIndex()) {
                if(tts?.speak(part,if(index==0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD,null,"moving-record-$index")!=TextToSpeech.SUCCESS) {
                    tts?.stop(); voiceUnavailable=true; break
                }
            }
        }
    }
    override fun onStop() { super.onStop(); if(lockRequired) unlocked=false; recognizer?.cancel(); listening = false; tts?.stop() }
    override fun onResume() { super.onResume(); model.billing.refresh() }
    override fun onDestroy() { recognizer?.destroy(); tts?.shutdown(); password?.fill('\u0000'); super.onDestroy() }
}

private fun java.io.InputStream.readBytesLimited(limit: Int): ByteArray {
    val output = java.io.ByteArrayOutputStream(); val buffer = ByteArray(8192)
    while (true) { val n = read(buffer); if (n < 0) break; require(output.size() + n <= limit); output.write(buffer, 0, n) }
    return output.toByteArray()
}

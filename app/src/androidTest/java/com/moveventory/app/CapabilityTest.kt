package com.moveventory.app

import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.speech.SpeechRecognizer
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class CapabilityTest {
    @Test fun packagedTranslationsAndRtl() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val expected=mapOf("fr-FR" to "Cartons","es-ES" to "Cajas","de-DE" to "Kartons","ar" to "الصناديق")
        expected.forEach { (tag,text) ->
            val config=Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
            val localized=context.createConfigurationContext(config)
            assertEquals(text,localized.getString(R.string.boxes))
            assertTrue(localized.getString(R.string.restore_detail,2,7).contains(String.format(Locale.forLanguageTag(tag),"%d",2)))
            if(tag=="ar") assertEquals(android.view.View.LAYOUT_DIRECTION_RTL, config.layoutDirection)
        }
    }
    @Test fun recordDeviceCapabilitiesWithoutRequestingPermissions() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val result=JSONObject().put("manufacturer",Build.MANUFACTURER).put("model",Build.MODEL).put("sdk",Build.VERSION.SDK_INT)
            .put("cameraHardware",context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY))
            .put("speechRecognitionServiceAvailable",SpeechRecognizer.isRecognitionAvailable(context))
            .put("printingFrameworkAvailable",context.getSystemService(Context.PRINT_SERVICE)!=null)
            .put("microphonePermissionGranted",context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)
            .put("cameraPermissionGranted",context.checkSelfPermission(android.Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)
            .put("internetPermissionForBilling",context.packageManager.getPackageInfo(context.packageName,PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty().contains(android.Manifest.permission.INTERNET))
            .put("cameraScanPhysicalPrintAndSpokenLanguageTests","NOT TESTED")
        val folder=File(context.getExternalFilesDir(null),"validation").apply { mkdirs() }
        File(folder,"device-capabilities.json").writeText(result.toString(2))
        assertTrue(result.getBoolean("internetPermissionForBilling"))
    }
}

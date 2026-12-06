package com.moveventory.app

import android.content.Context
import android.content.res.Configuration
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.util.Locale

/** The scanner is a separate native activity, outside the Compose locale provider. */
class LocalizedCaptureActivity:com.journeyapps.barcodescanner.CaptureActivity() {
    override fun attachBaseContext(newBase:Context) {
        val tag=runBlocking { newBase.preferences.data.first()[stringPreferencesKey("locale")] }.orEmpty()
        super.attachBaseContext(if(tag.isBlank()) newBase else newBase.createConfigurationContext(Configuration(newBase.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }))
    }
}

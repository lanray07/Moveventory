package com.moveventory.app

import android.content.res.Configuration
import androidx.test.platform.app.InstrumentationRegistry
import com.moveventory.app.domain.*
import org.junit.Assert.*
import org.junit.Test
import java.util.Locale

class VoiceCommandInstrumentedTest {
    @Test fun everyDraftLocaleParsesItsDisplayedCommandsAndLocalizedDigits() {
        val base=InstrumentationRegistry.getInstrumentation().targetContext
        val locales=listOf("en-GB","en-US","en-AU","es-ES","es-419","fr-FR","fr-CA","de-DE","it-IT","pt-BR","pt-PT","nl-NL","pl-PL","sv-SE","ja-JP","hi-IN","ar","tr-TR","id-ID","ko-KR","zh-Hans","zh-Hant")
        for(tag in locales) {
            val context=base.createConfigurationContext(Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) })
            val statuses=BoxStatus.entries.associate { it.name to context.getString(statusResource(it.name)) }
            val lexicon=VoiceLexicon(context.getString(R.string.command_search),context.getString(R.string.command_add),context.getString(R.string.command_status),statuses)
            assertEquals(tag,"Fixture cups",VoiceCommands.parse(lexicon.search+": Fixture cups",lexicon,emptyList())!!.text)
            assertEquals(tag,3,VoiceCommands.parse(lexicon.add+" ٣ Fixture cups",lexicon,emptyList())!!.quantity)
            assertEquals(tag,statuses.size,statuses.values.map { SearchText.normalize(it) }.toSet().size)
            val proposal=VoiceCommands.parse(lexicon.status+" KIT-001 "+statuses.getValue("PACKED"),lexicon,listOf("KIT-001"))
            assertEquals(tag,"PACKED",proposal!!.status)
            assertTrue(tag,context.getString(R.string.voice_command_help,lexicon.search,lexicon.add,lexicon.status).isNotBlank())
        }
    }
}

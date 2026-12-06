package com.moveventory.app

import com.moveventory.app.domain.*
import org.junit.Assert.*
import org.junit.Test

class VoiceCommandsTest {
    private val lexicon=VoiceLexicon("Search","Add","Mark",mapOf("PACKED" to "Packed","IN_TRANSIT" to "In transit"))
    @Test fun searchPreservesOriginalBelongingText() {
        assertEquals(VoiceProposal("SEARCH",text="Café machine & mugs"),VoiceCommands.parse("  Search: Café machine & mugs  ",lexicon,emptyList()))
    }
    @Test fun addUnderstandsUnicodeDecimalDigitsWithoutChangingTheName() {
        for(digits in listOf("3","٣","۳","३","３","𝟛")) for(space in listOf(" ","\u00a0","\u202f")) assertEquals(VoiceProposal("ADD",text="青いカップ",quantity=3),VoiceCommands.parse("Add$space$digits${space}青いカップ",lexicon,emptyList()))
    }
    @Test fun malformedOrUnboundedQuantitiesNeverProduceAMutationProposal() {
        for(value in listOf("0","-1","1.5","1,000","1000001","999999999999999999","three")) assertNull(value,VoiceCommands.parse("Add $value plates",lexicon,emptyList()))
        assertNull(VoiceCommands.parse("Add 3",lexicon,emptyList()))
    }
    @Test fun statusRequiresAnExactActiveBoxAndLocalizedStatus() {
        assertEquals(VoiceProposal("STATUS",boxCode="KIT-001",status="IN_TRANSIT"),VoiceCommands.parse("Mark kit-001 In transit",lexicon,listOf("KIT-001")))
        assertNull(VoiceCommands.parse("Mark OTHER-001 Packed",lexicon,listOf("KIT-001")))
        assertNull(VoiceCommands.parse("Mark KIT-001 Not packed",lexicon,listOf("KIT-001")))
    }
    @Test fun ambiguousCodesAndTranslatedStatusesAreRejected() {
        assertNull(VoiceCommands.parse("Mark KIT-001 Packed",lexicon,listOf("KIT-001","kit-001")))
        assertNull(VoiceCommands.parse("Mark KIT-001 Packed",lexicon.copy(statuses=mapOf("PACKED" to "Packed","SEALED" to "Packed")),listOf("KIT-001")))
    }
    @Test fun ordinaryWordsAndUnknownCommandsStayUninterpreted() {
        for(value in listOf("Searchlight","Additional plates","Please delete every box","Mark KIT-001","Search","Add","a".repeat(513))) assertNull(value,VoiceCommands.parse(value,lexicon,listOf("KIT-001")))
    }
    @Test fun nonLatinPrefixesAcceptNaturalSpacingAndFullWidthColon() {
        val ja=VoiceLexicon("検索","追加","状態",mapOf("PACKED" to "梱包済み"))
        assertEquals("マグカップ",VoiceCommands.parse("検索マグカップ",ja,emptyList())!!.text)
        assertEquals(3,VoiceCommands.parse("追加：３ マグカップ",ja,emptyList())!!.quantity)
        assertEquals("PACKED",VoiceCommands.parse("状態 KIT-001 梱包済み",ja,listOf("KIT-001"))!!.status)
    }
    @Test fun overlappingCommandLabelsDoNotGuessAnAction() {
        assertNull(VoiceCommands.parse("Add 3 plates",lexicon.copy(search="Add"),emptyList()))
    }
}

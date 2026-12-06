package com.moveventory.app

import com.moveventory.app.domain.*
import java.util.Locale
import org.junit.Test
import org.junit.Assert.*

class NumberInputTest {
    @Test fun localizedNumbersRoundTripAndPreservePartialDecimals() {
        for(tag in listOf("en-US","de-DE","fr-FR","hi-IN","ar","id-ID")) {
            val locale=Locale.forLanguageTag(tag)
            for(value in listOf("1","1234.56","12.","0.01")) assertEquals(tag,value,NumberInput.canonical(NumberInput.display(value,locale),locale))
        }
        assertEquals("1234.56",NumberInput.canonical("1.234,56",Locale.GERMANY))
        assertEquals("1234.56",NumberInput.canonical("1\u202f234,56",Locale.FRANCE))
        assertEquals("1234.56",NumberInput.canonical("١٬٢٣٤٫٥٦",Locale.forLanguageTag("ar")))
    }
    @Test fun currencyPrecisionIsValidatedWithoutFloatingPoint() {
        assertEquals("1.234",Money.parse("1.234","KWD").toPlainString())
        assertEquals("120.00",Money.parse("120","JPY").toPlainString())
        assertTrue(runCatching { Money.parse("120.01","JPY") }.isFailure)
        assertTrue(runCatching { Money.parse("1.234","GBP") }.isFailure)
        assertEquals("1.234",Money.totals(listOf("KWD" to "1.234"))["KWD"]!!.toPlainString())
    }
    @Test fun currencyDisplayUsesTheCurrencyPrecisionRatherThanTheLocaleDefault() {
        assertTrue(Money.format("1.234","KWD",Locale.UK).endsWith("1.234"))
        assertFalse(Money.format("120.00","JPY",Locale.US).contains("."))
        assertTrue(Money.format("1.20","GBP",Locale.UK).endsWith("1.20"))
    }
}

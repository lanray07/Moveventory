package com.moveventory.app

import com.moveventory.app.domain.*
import org.junit.Assert.*
import org.junit.Test

class DomainTest {
    @Test fun backwardStatusesNeedExplicitCorrection() { assertFalse(MovementPolicy.allowed("DELIVERED", "PACKING")); assertTrue(MovementPolicy.allowed("DELIVERED", "PACKING", true)); assertTrue(MovementPolicy.allowed("PLANNED", "DELIVERED")); assertFalse(MovementPolicy.allowed("ARCHIVED", "LOADED")) }
    @Test fun packingProgress() { assertEquals(68, percentage(34, 50)) }
    @Test fun taskProgress() { assertEquals(68, percentage(17, 25)) }
    @Test fun unknownPlanDoesNotInventPercentage() { assertNull(percentage(10, null)); assertNull(percentage(10, 0)) }
    @Test fun progressDoesNotOverflow() { assertEquals(100, percentage(Int.MAX_VALUE, Int.MAX_VALUE)) }
    @Test fun accentCaseAndPartialMatching() { assertTrue(SearchText.matches("cafe mach", "Café machine")) }
    @Test fun multilingualSearch() { assertTrue(SearchText.matches("電", "電視遙控器")); assertTrue(SearchText.matches("قهوة", "ماكينة قهوة")); assertTrue(SearchText.matches("リモ", "テレビ リモコン")) }
    @Test fun ftsSyntaxIsNeverPassedThrough() { val q = SearchText.query("\" OR * NOT coffee; DROP TABLE Box"); assertFalse(q.contains("\"")); assertFalse(q.contains(";")); assertTrue(q.matches(Regex("[a-z0-9x ]+"))) }
    @Test fun ngramsIncludePartialTerms() { val index = SearchText.index("Television remote").split(' ').toSet(); assertTrue(SearchText.query("evis").split(" ").all { it in index }) }
    @Test fun exactNameRanksAboveDescription() { assertTrue(SearchText.score("coffee machine", "Coffee machine", "KIT-007", "") > SearchText.score("coffee machine", "Accessories", "KIT-008", "Coffee machine manual")) }
    @Test fun allQueryWordsMustMatch() { assertFalse(SearchText.matches("coffee remote", "coffee machine")) }
    @Test fun qrRoundTripAndPrivacy() { val id = BoxQr.newId(); val payload = BoxQr.create(id); assertEquals(id, BoxQr.parse(payload)); assertEquals(51, payload.length); assertFalse(payload.contains("KIT")) }
    @Test fun urlsCommandsAndFutureVersionsAreRejected() { listOf("https://example.com", "MOVEVENTORY:V2:${BoxQr.newId()}", "MOVEVENTORY:V1:KIT-007", " MOVEVENTORY:V1:${BoxQr.newId()}", "javascript:alert(1)").forEach { assertNull(BoxQr.parse(it)) } }
    @Test fun qrMustBeRandomUuidV4() { assertNull(BoxQr.parse("MOVEVENTORY:V1:00000000-0000-0000-0000-000000000000")) }
    @Test fun budgetIsDecimalSafe() { assertEquals("160.00", Money.remaining("1000", listOf("840")).toPlainString()); assertEquals("0.00", Money.remaining("0.30", listOf("0.10", "0.20")).toPlainString()) }
    @Test fun depositNotDoubleCounted() { assertEquals("0.00", Money.outstanding("650", listOf("150", "500")).toPlainString()) }
    @Test fun quoteDifference() { assertEquals("170.00", Money.parse("820").subtract(Money.parse("650")).toPlainString()) }
    @Test fun currenciesRemainSeparate() { val totals = Money.totals(listOf("GBP" to "300", "EUR" to "450")); assertEquals("300.00", totals["GBP"]?.toPlainString()); assertEquals("450.00", totals["EUR"]?.toPlainString()) }
    @Test fun invalidMoneyRejected() { listOf("-1", "1.001", "NaN", "1e9", "1,000").forEach { assertTrue(runCatching { Money.parse(it) }.isFailure) } }
    @Test fun a4AndLetterGeometry() { assertEquals(4, LabelLayout().capacity); assertEquals(4, LabelLayout.letter().capacity); assertEquals(2, LabelLayout().pageCount(5)); assertEquals(2, LabelLayout(startSlot = 3).pageCount(2)) }
    @Test fun invalidDimensionsRejected() { assertTrue(runCatching { LabelLayout(labelWidthMm = 300f) }.isFailure); assertTrue(runCatching { LabelLayout(marginMm = Float.NaN) }.isFailure); assertTrue(runCatching { LabelLayout(startSlot = 4) }.isFailure) }
}

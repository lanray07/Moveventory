package com.moveventory.app.domain

import java.math.BigDecimal
import java.text.Normalizer
import java.util.Locale
import java.util.UUID

val packedStatuses=setOf("PACKED","SEALED","READY","LOADED","IN_TRANSIT","DELIVERED","STORAGE","UNPACKING","UNPACKED")

object SearchText {
    fun normalize(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFKD)
        .replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim().replace(Regex("\\s+"), " ")

    // Encoded n-grams avoid MATCH operators, punctuation and SQL syntax in user input.
    private fun encoded(value: String) = "g" + value.codePoints().toArray().joinToString("x") { it.toString(16) }
    fun index(value: String): String = normalize(value).split(" ").flatMap { word ->
        val chars = word.codePoints().toArray()
        (1..minOf(3, chars.size)).flatMap { n ->
            (0..chars.size - n).map { start -> encoded(String(chars, start, n)) }
        }
    }.distinct().joinToString(" ")

    fun query(value: String): String = normalize(value).split(" ").filter { it.isNotBlank() }.flatMap { word ->
        val chars = word.codePoints().toArray()
        val n = minOf(3, chars.size)
        (0..chars.size - n).map { start -> encoded(String(chars, start, n)) }
    // Whitespace is intersection in both standard and enhanced FTS3/4 syntax.
    // Explicit AND is treated as a literal token by some Fire OS SQLite builds.
    }.distinct().joinToString(" ")

    fun matches(query: String, text: String) = normalize(query).split(" ").filter { it.isNotEmpty() }
        .all { normalize(text).contains(it) }

    fun score(query: String, name: String, code: String, rest: String): Int {
        val q = normalize(query); val n = normalize(name); val c = normalize(code)
        return when { c == q -> 1000; n == q -> 900; n.startsWith(q) -> 800; n.contains(q) -> 700; c.contains(q) -> 600; else -> 100 } +
            q.split(" ").count { normalize(rest).contains(it) }
    }
}

object BoxQr {
    const val PREFIX = "MOVEVENTORY:V1:"
    private val pattern = Regex("^MOVEVENTORY:V1:([0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12})$")
    fun create(id: String): String { require(parse(PREFIX + id) != null) { "Invalid box identifier" }; return PREFIX + id }
    fun parse(payload: String): String? = if (payload.length == 51) pattern.matchEntire(payload)?.groupValues?.get(1) else null
    fun newId(): String = UUID.randomUUID().toString()
}

enum class BoxStatus { PLANNED, PACKING, PACKED, SEALED, READY, LOADED, IN_TRANSIT, DELIVERED, STORAGE, UNPACKING, UNPACKED, UNACCOUNTED, DAMAGED, ARCHIVED }

object MovementPolicy {
    private val order = listOf("PLANNED", "PACKING", "PACKED", "SEALED", "READY", "LOADED", "IN_TRANSIT", "DELIVERED", "UNPACKING", "UNPACKED")
    fun allowed(from: String, to: String, correction: Boolean = false): Boolean {
        if(from !in BoxStatus.entries.map { it.name } || to !in BoxStatus.entries.map { it.name }) return false
        if(correction || from == to) return true
        if(to in listOf("ARCHIVED", "DAMAGED", "UNACCOUNTED", "STORAGE")) return from != "ARCHIVED"
        if(from in listOf("STORAGE", "DAMAGED", "UNACCOUNTED")) return to in listOf("READY", "LOADED", "IN_TRANSIT", "DELIVERED", "UNPACKING", "UNPACKED")
        return from in order && to in order && order.indexOf(to) >= order.indexOf(from)
    }
}

object Money {
    fun format(value:String,currency:String,locale:Locale):String = java.text.NumberFormat.getCurrencyInstance(locale).apply {
        val unit=java.util.Currency.getInstance(currency)
        this.currency=unit
        val digits=unit.defaultFractionDigits.coerceIn(0,4)
        minimumFractionDigits=digits; maximumFractionDigits=digits
    }.format(BigDecimal(value))
    fun parse(value: String,currency:String?=null): BigDecimal {
        val precision=currency?.let { java.util.Currency.getInstance(it).defaultFractionDigits.coerceIn(0,4) } ?: 2
        require(Regex("[0-9]{1,12}(\\.[0-9]{1,4})?").matches(value))
        val amount=BigDecimal(value)
        require(amount.stripTrailingZeros().scale()<=precision)
        return amount.setScale(maxOf(2,precision))
    }
    fun remaining(budget: String, actual: List<String>) = parse(budget).subtract(actual.fold(BigDecimal.ZERO) { a, b -> a + parse(b) })
    fun outstanding(quote: String, payments: List<String>) = remaining(quote, payments)
    fun totals(values: List<Pair<String, String>>): Map<String, BigDecimal> = values.groupBy { it.first }.mapValues { (_, v) -> v.fold(BigDecimal.ZERO) { a, p -> a + parse(p.second,p.first) } }
}

fun percentage(done: Int, total: Int?): Int? = if (total == null || total <= 0) null else ((done.toLong() * 100) / total).coerceIn(0, 100).toInt()

data class LabelLayout(val paperWidthMm: Float = 210f, val paperHeightMm: Float = 297f,
    val labelWidthMm: Float = 92f, val labelHeightMm: Float = 128f, val marginMm: Float = 10f,
    val gapMm: Float = 6f, val startSlot: Int = 0) {
    init {
        require(listOf(paperWidthMm, paperHeightMm, labelWidthMm, labelHeightMm, marginMm, gapMm).all { it.isFinite() })
        require(paperWidthMm in 50f..500f && paperHeightMm in 50f..500f)
        require(labelWidthMm >= 70f && labelHeightMm >= 90f && marginMm >= 3f && gapMm >= 0f)
        require(columns > 0 && rows > 0 && startSlot in 0 until capacity)
    }
    val columns: Int get() = ((paperWidthMm - 2 * marginMm + gapMm) / (labelWidthMm + gapMm)).toInt()
    val rows: Int get() = ((paperHeightMm - 2 * marginMm + gapMm) / (labelHeightMm + gapMm)).toInt()
    val capacity: Int get() = columns * rows
    fun pageCount(count: Int): Int { require(count > 0); return (count + startSlot + capacity - 1) / capacity }
    companion object {
        fun letter() = LabelLayout(215.9f, 279.4f, 94f, 124f)
        fun single() = LabelLayout(150f, 110f, 140f, 100f, 5f, 0f)
    }
}

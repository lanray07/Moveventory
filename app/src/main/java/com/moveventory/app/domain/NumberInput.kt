package com.moveventory.app.domain

import java.text.DecimalFormatSymbols
import java.util.Locale

object NumberInput {
    fun display(value:String,locale:Locale):String {
        val symbols=DecimalFormatSymbols.getInstance(locale)
        return value.map { if(it=='.') symbols.decimalSeparator else if(it in '0'..'9') (symbols.zeroDigit.code+it.digitToInt()).toChar() else it }.joinToString("")
    }
    fun canonical(value:String,locale:Locale):String {
        val symbols=DecimalFormatSymbols.getInstance(locale)
        val digits=value.map { val n=Character.digit(it,10); if(n>=0) ('0'.code+n).toChar() else it }.joinToString("")
        val group=symbols.groupingSeparator
        val grouped=digits.contains(symbols.decimalSeparator) || Regex("[0-9]{1,3}("+Regex.escape(group.toString())+"[0-9]{3})+").matches(digits)
        return digits.filterNot { (grouped && it==group) || it=='\u00a0' || it=='\u202f' }.map { if(it==symbols.decimalSeparator || it=='\u066b') '.' else it }.joinToString("")
    }
}

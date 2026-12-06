package com.moveventory.app.domain

import java.text.DecimalFormatSymbols
import java.util.Locale

object NumberInput {
    fun asciiDigits(value:String):String = value.filterNot { it in "\u061c\u200e\u200f\u202a\u202b\u202c\u202d\u202e\u2066\u2067\u2068\u2069" }.map {
        val digit=Character.digit(it,10)
        if(digit>=0) ('0'.code+digit).toChar() else if(it=='\u2212') '-' else it
    }.joinToString("")
    fun display(value:String,locale:Locale):String {
        val symbols=DecimalFormatSymbols.getInstance(locale)
        return value.map { if(it=='.') symbols.decimalSeparator else if(it in '0'..'9') (symbols.zeroDigit.code+it.digitToInt()).toChar() else it }.joinToString("")
    }
    fun canonical(value:String,locale:Locale):String {
        val symbols=DecimalFormatSymbols.getInstance(locale)
        val digits=asciiDigits(value)
        val group=symbols.groupingSeparator
        val escaped=Regex.escape(group.toString())
        val indian=locale.country in setOf("IN","BD","NP","PK","LK") && Regex("-?[0-9]{1,2}("+escaped+"[0-9]{2})*"+escaped+"[0-9]{3}").matches(digits)
        val grouped=digits.contains(symbols.decimalSeparator) || indian || Regex("-?[0-9]{1,3}("+escaped+"[0-9]{3})+").matches(digits)
        return digits.filterNot { (grouped && it==group) || it=='\u00a0' || it=='\u202f' }.map { if(it==symbols.decimalSeparator || it=='\u066b') '.' else it }.joinToString("")
    }
}

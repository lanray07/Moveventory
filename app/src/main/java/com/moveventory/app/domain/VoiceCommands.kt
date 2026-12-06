package com.moveventory.app.domain

/** Local, explicit command grammar. Results are proposals; this module never writes records. */
data class VoiceLexicon(val search:String,val add:String,val status:String,val statuses:Map<String,String>)
data class VoiceProposal(val action:String,val text:String="",val quantity:Int=1,val boxCode:String?=null,val status:String?=null)

object VoiceCommands {
    fun parse(transcript:String,lexicon:VoiceLexicon,activeBoxCodes:List<String>):VoiceProposal? {
        val input=transcript.trim()
        if(input.isEmpty() || input.length>512) return null
        val commands=listOf("SEARCH" to lexicon.search,"ADD" to lexicon.add,"STATUS" to lexicon.status)
            .mapNotNull { (action,prefix)->remainder(input,prefix)?.let { action to it } }
        if(commands.size!=1) return null
        val (action,rest)=commands.single()
        return when(action) {
            "SEARCH"->rest.takeIf { it.length in 1..160 }?.let { VoiceProposal(action,text=it) }
            "ADD"->{
                val parts=rest.split(Regex("[\\p{Z}\\s]+"),limit=2)
                if(parts.size!=2 || parts[1].length !in 1..160) return null
                val digits=parts[0].codePoints().toArray().map { Character.digit(it,10).takeIf { d->d>=0 } ?: return null }.joinToString("")
                val quantity=digits.toIntOrNull()?.takeIf { it in 1..1_000_000 } ?: return null
                VoiceProposal(action,text=parts[1],quantity=quantity)
            }
            "STATUS"->{
                val parts=rest.split(Regex("[\\p{Z}\\s]+"),limit=2)
                if(parts.size!=2) return null
                val code=activeBoxCodes.singleOrNull { it.equals(parts[0],ignoreCase=true) } ?: return null
                val statuses=lexicon.statuses.filterValues { SearchText.normalize(it)==SearchText.normalize(parts[1]) }.keys
                val status=statuses.singleOrNull()?.takeIf { candidate->BoxStatus.entries.any { it.name==candidate } } ?: return null
                VoiceProposal(action,boxCode=code,status=status)
            }
            else->null
        }
    }

    private fun remainder(input:String,prefix:String):String? {
        val word=prefix.trim()
        if(word.isEmpty() || !input.startsWith(word,ignoreCase=true)) return null
        val rest=input.substring(word.length)
        if(rest.isEmpty()) return null
        val script=Character.UnicodeScript.of(word.last().code)
        val unspaced=script in setOf(Character.UnicodeScript.HAN,Character.UnicodeScript.HIRAGANA,Character.UnicodeScript.KATAKANA,Character.UnicodeScript.HANGUL)
        if(!unspaced && !rest.first().isWhitespace() && rest.first() !in ":：") return null
        return rest.trimStart().removePrefix(":").removePrefix("：").trim().takeIf { it.isNotEmpty() }
    }
}

package com.moveventory.app

/** Retain every character while keeping requests below engine limits. */
fun speechChunks(text:String,limit:Int):List<String> {
    require(limit>=2)
    val result=mutableListOf<String>(); var start=0
    while(start<text.length) {
        var end=minOf(text.length,start+limit)
        if(end<text.length) {
            val boundary=text.lastIndexOfAny(charArrayOf('\n',' ','.','。','،'),end-1)
            if(boundary>=start+limit/2) end=boundary+1
            if(end<text.length && Character.isHighSurrogate(text[end-1]) && Character.isLowSurrogate(text[end])) end--
        }
        result+=text.substring(start,end); start=end
    }
    return result
}

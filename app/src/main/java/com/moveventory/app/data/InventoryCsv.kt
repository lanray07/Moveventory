package com.moveventory.app.data

/** RFC 4180 quoting plus spreadsheet formula protection for every user-controlled cell. */
object InventoryCsv {
    fun cell(value:String):String {
        val safe=if(value.trimStart().firstOrNull() in listOf('=','+','-','@','\t','\r') || value.startsWith('\t') || value.startsWith('\r')) "'"+value else value
        return "\""+safe.replace("\"","\"\"")+"\""
    }
    fun write(snapshot:Snapshot,projectId:String,out:java.io.OutputStream) {
        out.bufferedWriter(Charsets.UTF_8).use { w->
            w.write("\uFEFF")
            fun row(values:List<String>) { w.write(values.joinToString(",") { cell(it) }); w.write("\r\n") }
            // Stable interchange field identifiers, independent of display language.
            row(listOf("box_code","box_name","source_room","destination_room","status","item_name","quantity"))
            snapshot.boxes.filter { it.projectId==projectId }.sortedBy { it.code }.forEach { b->
                val items=snapshot.items.filter { it.boxId==b.id }
                val base=listOf(b.code,b.name,b.sourceRoom,b.destination,b.status)
                if(items.isEmpty()) row(base+listOf("","")) else items.forEach { row(base+listOf(it.name,it.quantity.toString())) }
            }
        }
    }
}

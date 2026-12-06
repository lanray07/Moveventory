package com.moveventory.app

import com.moveventory.app.data.*
import org.junit.Test
import org.junit.Assert.*

class CsvTest {
    @Test fun quotesCommasNewlinesAndNeutralisesFormulas() {
        assertEquals("\"a,\"\"b\"\"\n\"",InventoryCsv.cell("a,\"b\"\n"))
        listOf("=CMD()"," +1","-2","@SUM(A1)","\tformula").forEach { assertTrue(InventoryCsv.cell(it).startsWith("\"'")) }
    }
    @Test fun exportExcludesPrivateFieldsAndOtherProjects() {
        val b=Box(projectId="p",code="KIT-001",name="Kitchen",notes="PRIVATE_NOTE")
        val s=Snapshot(boxes=listOf(b,b.copy(id="other",projectId="q",name="OTHER_PROJECT")),items=listOf(Item(boxId=b.id,name="Café mugs",quantity=2,description="PRIVATE_DESCRIPTION")))
        val output=java.io.ByteArrayOutputStream(); InventoryCsv.write(s,"p",output)
        val csv=output.toString("UTF-8")
        assertTrue(csv.contains("Café mugs")); assertFalse(csv.contains("PRIVATE")); assertFalse(csv.contains("OTHER_PROJECT")); assertTrue(csv.endsWith("\r\n"))
    }
}

package com.moveventory.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import com.moveventory.app.data.*
import com.moveventory.app.domain.*
import com.moveventory.app.labels.*
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class InventoryInstrumentedTest {
    private lateinit var db: InventoryDatabase; private lateinit var repo: InventoryRepository; private lateinit var context: Context
    @Before fun setup() { context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, InventoryDatabase::class.java).build(); repo = InventoryRepository(db) }
    @After fun close() { db.close() }
    private suspend fun fixture(): Pair<Box,Box> {
        val p = Project(name = "Fictional demonstration move", plannedBoxes = 50, budget = "1000.00")
        repo.dao.project(p)
        val a = repo.createBox(p.id, "Kitchen appliances", "KIT", "Old kitchen", "New kitchen", true, false, true)
        val b = repo.createBox(p.id, "Living room essentials", "LIV", "Living room", "Living room", false, false, true)
        return a to b
    }
    @Test fun partialTransferUpdatesIndexAndPreservesTotals() = runBlocking {
        val (a,b) = fixture(); val item = Item(boxId = a.id, name = "Plates", quantity = 10); repo.saveItem(item)
        repo.transfer(item.id, b.id, 4)
        assertEquals(6, repo.dao.contents(a.id).single().quantity); assertEquals(4, repo.dao.contents(b.id).single().quantity)
        assertEquals(setOf(a.id,b.id), repo.dao.search(SearchText.query("plat")).toSet()); assertEquals(1, repo.snapshot().transfers.size)
    }
    @Test fun fullTransferRemovesOldSearchAssociation() = runBlocking {
        val (a,b) = fixture(); val item = Item(boxId = a.id, name = "Coffee machine"); repo.saveItem(item); repo.transfer(item.id,b.id,1)
        assertEquals(listOf(b.id), repo.dao.search(SearchText.query("coffee machine"))); assertTrue(repo.dao.contents(a.id).isEmpty())
    }
    @Test fun ftsIntersectionIsCompatibleWithDeviceSqlite() = runBlocking {
        val (a,_) = fixture(); repo.saveItem(Item(boxId=a.id,name="Coffee machine"))
        val query=SearchText.query("coffee machine")
        assertEquals(listOf(a.id),repo.dao.search(query))
        assertTrue(repo.dao.search(SearchText.query("coffee screwdriver")).isEmpty())
    }
    @Test fun duplicateNamesAndAccentedMultilingualSearch() = runBlocking {
        val (a,b) = fixture()
        repo.saveItem(Item(boxId=a.id,name="Télévision remote", tags="電視 قهوة")); repo.saveItem(Item(boxId=b.id,name="Télévision remote"))
        assertEquals(setOf(a.id,b.id),repo.dao.search(SearchText.query("television rem")).toSet())
        assertEquals(listOf(a.id), repo.dao.search(SearchText.query("電視"))); assertEquals(listOf(a.id),repo.dao.search(SearchText.query("قهوة")))
    }
    @Test fun duplicateStatusDoesNotDuplicateMovement() = runBlocking {
        val (a,_) = fixture(); repo.saveBox(a.copy(status="DELIVERED", location="Kitchen")); repo.saveBox(a.copy(status="DELIVERED",location="Kitchen"))
        assertEquals(1, repo.snapshot().movements.size)
    }
    @Test fun invalidTransfersRollBack() = runBlocking {
        val (a,b) = fixture(); val item = Item(boxId=a.id,name="Mugs",quantity=3); repo.saveItem(item)
        assertTrue(runCatching { repo.transfer(item.id,b.id,4) }.isFailure)
        assertEquals(3,repo.dao.contents(a.id).single().quantity); assertTrue(repo.dao.contents(b.id).isEmpty())
    }
    @Test fun uniqueCodesAndOpaqueIds() = runBlocking {
        val (a,_) = fixture(); val b = repo.createBox(a.projectId,"Kitchen appliances","KIT","","",false,false,false)
        assertNotEquals(a.id,b.id); assertEquals("KIT-002",b.code)
        assertTrue(runCatching { repo.saveBox(b.copy(code=a.code)) }.isFailure)
    }
    @Test fun backupRestoresIdsHistoryAndSearch() = runBlocking {
        val (a,_) = fixture(); repo.saveItem(Item(boxId=a.id,name="Coffee machine")); repo.saveBox(a.copy(status="LOADED"))
        val backup = Backup.encrypt(repo.snapshot(),"correct horse moving box".toCharArray())
        assertTrue(runCatching { Backup.decrypt(backup,"wrong password".toCharArray()) }.isFailure)
        val restored = Backup.decrypt(backup,"correct horse moving box".toCharArray()); repo.restore(restored)
        assertEquals(a.id,BoxQr.parse(BoxQr.create(a.id))); assertNotNull(repo.dao.boxById(a.id))
        assertEquals(1,repo.snapshot().movements.size); assertEquals(listOf(a.id),repo.dao.search(SearchText.query("coffee")))
        backup[backup.lastIndex] = (backup.last().toInt() xor 1).toByte()
        assertTrue(runCatching { Backup.decrypt(backup,"correct horse moving box".toCharArray()) }.isFailure)
    }
    @Test fun invalidRestoreDoesNotDestroyCurrentRecords() = runBlocking {
        val (a,_) = fixture(); val original = repo.snapshot()
        assertTrue(runCatching { repo.restore(original.copy(items=listOf(Item(boxId="missing",name="Invalid")))) }.isFailure)
        assertNotNull(repo.dao.boxById(a.id))
    }
    @Test fun persistentDatabaseReopensWithSameQr() = runBlocking {
        val name = "persistence-test.db"; context.deleteDatabase(name)
        val disk = Room.databaseBuilder(context,InventoryDatabase::class.java,name).build(); val r = InventoryRepository(disk)
        val p = Project(name="Persistence test"); r.dao.project(p); val b = r.createBox(p.id,"Kitchen","KIT","","Kitchen",false,false,false)
        r.saveItem(Item(boxId=b.id,name="Kettle")); disk.close()
        val again = Room.databaseBuilder(context,InventoryDatabase::class.java,name).build()
        assertEquals(b.id,again.dao().boxById(BoxQr.parse(BoxQr.create(b.id))!!)!!.id); assertEquals("Kettle",again.dao().contents(b.id).single().name)
        again.close(); context.deleteDatabase(name); Unit
    }
    private fun decode(bitmap: Bitmap): String {
        val pixels = IntArray(bitmap.width * bitmap.height); bitmap.getPixels(pixels,0,bitmap.width,0,0,bitmap.width,bitmap.height)
        return MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(bitmap.width,bitmap.height,pixels))),
            mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),DecodeHintType.TRY_HARDER to true)).text
    }
    @Test fun qrBitmapAndActualPdfPagesDecode() = runBlocking {
        val (original,b) = fixture()
        repo.deleteBox(original)
        // Retained detector failure: the default QR mask is valid but unreadable by normal detection.
        val a = original.copy(id="05906144-74fa-45e8-969e-a2ed5409c715")
        repo.saveBox(a,new=true)
        val copy = LabelCopy("DELIVER TO","FRAGILE","HEAVY","OPEN FIRST","Private local record · scan with Moveventory","Contents")
        val bedroom = repo.createBox(a.projectId,"Bedroom linens","BED","Bedroom","New bedroom",false,false,true)
        val office = repo.createBox(a.projectId,"Office cables","OFF","Office","New office",false,false,false)
        val coffee = repo.createBox(a.projectId,"Coffee essentials","KIT","Kitchen","New kitchen",true,false,true)
        val records = listOf(a,b,bedroom,office,coffee).map { LabelRecord(it,"PRIVATE-SECRET-CONTENTS") }
        val folder = File(context.getExternalFilesDir(null),"validation").apply { mkdirs() }
        for ((name,layout) in listOf("A4" to LabelLayout(),"Letter" to LabelLayout.letter(),"Single" to LabelLayout.single(),"Used-sheet" to LabelLayout(startSlot=2))) {
            val file = File(folder,"Moveventory-$name.pdf"); file.outputStream().use { LabelRenderer.pdf(records,layout,LabelOptions(),copy,it) }
            PdfRenderer(ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY)).use { renderer ->
                assertEquals(layout.pageCount(records.size),renderer.pageCount)
                for(pageIndex in 0 until renderer.pageCount) renderer.openPage(pageIndex).use { page ->
                    assertEquals(layout.paperWidthMm.toDouble()*72/25.4,page.width.toDouble(),0.51)
                    assertEquals(layout.paperHeightMm.toDouble()*72/25.4,page.height.toDouble(),0.51)
                    val scale = 3f
                    val image = Bitmap.createBitmap((page.width*scale).toInt(),(page.height*scale).toInt(),Bitmap.Config.ARGB_8888)
                    image.eraseColor(android.graphics.Color.WHITE); page.render(image,null,null,PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                    if(pageIndex==0) File(folder,"$name-page-1.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG,100,it) }
                    for(slot in 0 until layout.capacity) {
                        val i = pageIndex*layout.capacity+slot-layout.startSlot; if(i !in records.indices) continue
                        val factor=72f/25.4f*scale
                        val x=((layout.marginMm+slot%layout.columns*(layout.labelWidthMm+layout.gapMm))*factor).toInt()
                        val y=((layout.marginMm+slot/layout.columns*(layout.labelHeightMm+layout.gapMm))*factor).toInt()
                        val crop=Bitmap.createBitmap(image,x,y,(layout.labelWidthMm*factor).toInt(),(layout.labelHeightMm*factor).toInt())
                        val payload=try { decode(crop) } catch (error: Exception) {
                            File(folder,"failed-$name-page-${pageIndex+1}-slot-$slot.png").outputStream().use { crop.compress(Bitmap.CompressFormat.PNG,100,it) }
                            throw AssertionError("QR decode failed: $name page ${pageIndex+1} slot $slot (${records[i].box.code})",error)
                        }
                        assertEquals(BoxQr.create(records[i].box.id),payload)
                        assertEquals(records[i].box.name,repo.dao.boxById(BoxQr.parse(payload)!!)!!.name)
                        crop.recycle()
                    }; image.recycle()
                }
            }
        }
        val qr = LabelRenderer.qrBitmap(a.id); assertEquals(BoxQr.create(a.id),decode(qr)); qr.recycle()
        val label = LabelRenderer.labelBitmap(records.first(),LabelLayout(),LabelOptions(),copy,300)
        assertEquals(BoxQr.create(a.id),decode(label)); File(folder,"Moveventory-label.png").outputStream().use { label.compress(Bitmap.CompressFormat.PNG,100,it) }; label.recycle()
    }
}

package com.moveventory.app

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.moveventory.app.data.*
import com.moveventory.app.domain.BoxQr
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*

class PlanningInstrumentedTest {
    private val context get()=InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db:InventoryDatabase
    private lateinit var repo:InventoryRepository
    @Before fun setup() { db=Room.inMemoryDatabaseBuilder(context,InventoryDatabase::class.java).build(); repo=InventoryRepository(db,AttachmentCipher(context)) { true } }
    @After fun close() { db.close() }
    private suspend fun seed():Pair<Project,Box> { val p=Project(name="Existing move",movingDate="2027-02-20"); repo.dao.project(p); return p to repo.createBox(p.id,"Kitchen","KIT","Kitchen","Kitchen",false,false,true) }
    @Test fun duplicatePreservesOnlyStructureAndCreatesNewIdentities()=runBlocking {
        val (p,b)=seed(); val room=RoomRecord(projectId=p.id,name="Kitchen"); repo.dao.room(room)
        val task=MovingTask(projectId=p.id,title="Pack kitchen",done=true,dueDate="2027-01-01"); repo.dao.task(task)
        repo.savePlan(RoomPlan(room.id,plannedBoxes="8",checklist="[x] Supplies\nPack"))
        repo.savePlan(TaskPlan(task.id,roomId=room.id)); db.operations().taskOption(TaskOptions(task.id,reminder=true,relativeDays=7))
        repo.saveItem(Item(boxId=b.id,name="Coffee machine")); repo.savePlan(BoxPlan(b.id,weight="8.5",packingDate="2027-01-01"))
        repo.dao.expense(Expense(projectId=p.id,title="Supplies",amount="20",currency="GBP"))
        val copy=repo.duplicateProject(p.id,"Fresh move"); val s=repo.snapshot(); val copied=s.boxes.single { it.projectId==copy.id }
        assertNotEquals(b.id,copied.id); assertEquals(b.code,copied.code); assertEquals("PLANNED",copied.status); assertEquals("",copy.movingDate)
        assertTrue(s.items.none { it.boxId==copied.id }); assertTrue(s.expenses.none { it.projectId==copy.id }); assertTrue(s.movements.none { it.boxId==copied.id })
        val ct=s.tasks.single { it.projectId==copy.id }; assertFalse(ct.done); assertEquals("",ct.dueDate); assertFalse(s.operations.taskOptions.single { it.taskId==ct.id }.reminder)
        assertEquals(s.rooms.single { it.projectId==copy.id }.id,s.planning.taskPlans.single { it.taskId==ct.id }.roomId)
        assertEquals("",s.planning.boxPlans.single { it.boxId==copied.id }.packingDate)
        assertEquals(1,repo.dao.contents(b.id).size)
    }
    @Test fun deleteProjectErasesOnlyItsRecordsAndEncryptedBodies()=runBlocking {
        val (p,b)=seed(); val other=Project(name="Keep me"); repo.dao.project(other)
        val a=repo.addAttachment(p.id,b.id,"Private.pdf","application/pdf","%PDF-1.7 private".toByteArray())
        repo.savePlan(AttachmentPlan(a.id,category="QUOTE")); repo.savePlan(ProjectPlan(p.id,notes="private"))
        repo.deleteProject(p.id); val s=repo.snapshot()
        assertEquals(listOf(other),s.projects); assertTrue(s.boxes.isEmpty()); assertTrue(s.planning.projectPlans.isEmpty()); assertTrue(s.operations.attachments.isEmpty())
        assertTrue(runCatching { repo.attachmentCipher!!.decrypt(a.payload) }.isFailure); assertTrue(repo.dao.search(com.moveventory.app.domain.SearchText.query("Kitchen")).isEmpty())
    }
    @Test fun roomDeletionClearsLinksAndPreservesBoxQr()=runBlocking {
        val (p,b)=seed(); val room=RoomRecord(projectId=p.id,name="Kitchen"); repo.dao.room(room); val task=MovingTask(projectId=p.id,title="Pack"); repo.dao.task(task)
        val property=PropertyProfile(projectId=p.id,label="Old home"); db.operations().property(property)
        val plan=RoomPlan(room.id,propertyId=property.id,plannedBoxes="3",notes="Keep these notes",checklist="[x] Supplies\nPack")
        repo.savePlan(plan); repo.removeProperty(property)
        assertEquals(plan.copy(propertyId=""),repo.snapshot().planning.roomPlans.single())
        repo.savePlan(TaskPlan(task.id,roomId=room.id)); repo.removeRoom(room)
        val s=repo.snapshot(); assertTrue(s.rooms.isEmpty()); assertTrue(s.planning.roomPlans.isEmpty()); assertEquals("",s.planning.taskPlans.single().roomId)
        assertEquals(b.id,repo.dao.boxById(b.id)!!.id); assertEquals("",repo.dao.boxById(b.id)!!.destination); InventoryRepository.validateSnapshot(s)
    }
    @Test fun mergeAndUnboxPreserveQuantitiesDocumentLinksAndHistory()=runBlocking {
        val (p,b)=seed(); val a=Item(boxId=b.id,name="Cups",quantity=3); val c=Item(boxId=b.id,name="Cups",quantity=2)
        repo.saveItem(a); repo.saveItem(c); repo.saveItemOptions(ItemOptions(a.id,unpacked=1)); repo.saveItemOptions(ItemOptions(c.id,unpacked=1))
        repo.savePlan(ItemPlan(a.id,"sets")); repo.savePlan(ItemPlan(c.id,"sets"))
        val doc=repo.addAttachment(p.id,b.id,"Cups.pdf","application/pdf","%PDF-1.7 fixture".toByteArray()); repo.savePlan(AttachmentPlan(doc.id,itemId=a.id))
        repo.mergeItems(a.id,c.id); assertNull(repo.dao.itemById(a.id)); assertEquals(5,repo.dao.itemById(c.id)!!.quantity)
        assertEquals(2,repo.snapshot().operations.itemOptions.single().unpacked); assertEquals(c.id,repo.snapshot().planning.attachmentPlans.single().itemId)
        repo.unboxItem(c.id,2); assertEquals(3,repo.dao.itemById(c.id)!!.quantity); assertEquals(2,repo.snapshot().operations.loose.single().quantity)
        repo.unboxItem(c.id,3); val s=repo.snapshot(); assertTrue(s.items.isEmpty()); assertEquals(5,s.operations.loose.sumOf { it.quantity }); assertEquals("",s.planning.attachmentPlans.single().itemId)
        assertTrue(s.transfers.any { it.toBoxId.isEmpty() }); InventoryRepository.validateSnapshot(s); repo.deleteAll()
    }
    @Test fun incompatibleMergeAndCrossProjectLinksAreRejectedAtomically()=runBlocking {
        val (p,b)=seed(); val a=Item(boxId=b.id,name="Cups"); val c=a.copy(id=BoxQr.newId()); repo.saveItem(a); repo.saveItem(c)
        repo.savePlan(ItemPlan(a.id,"sets")); assertTrue(runCatching { repo.mergeItems(a.id,c.id) }.isFailure); assertEquals(2,repo.dao.contents(b.id).size)
        val foreign=Project(name="Another household"); repo.dao.project(foreign); val property=PropertyProfile(projectId=foreign.id,label="Private home"); db.operations().property(property)
        val room=RoomRecord(projectId=p.id,name="Kitchen"); repo.dao.room(room)
        assertTrue(runCatching { repo.savePlan(RoomPlan(room.id,propertyId=property.id)) }.isFailure); assertTrue(repo.snapshot().planning.roomPlans.isEmpty())
    }
    @Test fun quoteChangesCannotEraseOrUndercutPayments()=runBlocking {
        val (p,_)=seed(); val q=Quote(projectId=p.id,company="Recorded company",amount="650",currency="GBP",services="Moving"); repo.saveQuote(q)
        repo.savePlan(QuotePlan(q.id,deposit="150",quoteDate="2027-01-01",expiryDate="2027-01-15",packing="NO"))
        repo.recordPayment(QuotePayment(quoteId=q.id,amount="150",currency="GBP"))
        assertTrue(runCatching { repo.saveQuote(q.copy(amount="100")) }.isFailure); assertTrue(runCatching { repo.saveQuote(q.copy(currency="EUR")) }.isFailure)
        assertTrue(runCatching { repo.removeQuote(q) }.isFailure); repo.saveQuote(q.copy(amount="700")); assertEquals("700",repo.snapshot().quotes.single().amount)
        assertEquals("150",repo.snapshot().planning.quotePlans.single().deposit)
    }
    @Test fun planningSurvivesEncryptedBackupAndInvalidRestoreRollsBack()=runBlocking {
        val (p,b)=seed(); repo.savePlan(ProjectPlan(p.id,packingStart="2027-01-01",completionDate="2027-02-25",notes="Private move"))
        repo.savePlan(BoxPlan(b.id,length="30.5",weight="12.25",priority="ESSENTIAL")); val before=repo.exportSnapshot()
        val restored=Backup.decrypt(Backup.encrypt(before,"a long fixture password".toCharArray()),"a long fixture password".toCharArray()); repo.restore(restored)
        assertEquals(before.planning,repo.snapshot().planning)
        val invalid=restored.copy(planning=restored.planning.copy(boxPlans=listOf(BoxPlan(b.id,weight="-1"))))
        assertTrue(runCatching { repo.restore(invalid) }.isFailure); assertEquals(before.planning,repo.snapshot().planning)
    }
    @Test fun photoTransformsPreservePixelsAndProduceValidEncryptedImageInput() {
        val bitmap=android.graphics.Bitmap.createBitmap(80,40,android.graphics.Bitmap.Config.ARGB_8888); bitmap.eraseColor(android.graphics.Color.BLUE)
        val rotated=PhotoTools.rotate(bitmap); val cropped=PhotoTools.crop(rotated)
        try { assertEquals(40,rotated.width); assertEquals(80,rotated.height); assertEquals(40,cropped.width); assertEquals(40,cropped.height)
            val bytes=PhotoTools.jpeg(cropped); assertTrue(AttachmentFiles.matches(bytes,"image/jpeg")); val decoded=android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.size)
            assertEquals(40,decoded.width); assertTrue(android.graphics.Color.blue(decoded.getPixel(10,10))>240); assertTrue(android.graphics.Color.red(decoded.getPixel(10,10))<10); decoded.recycle()
        } finally { bitmap.recycle(); rotated.recycle(); if(cropped!==rotated) cropped.recycle() }
    }
    @Test fun versionTwoMigrationPreservesRecordedPayments()=runBlocking {
        val name="planning-v2-migration.db"; context.deleteDatabase(name)
        val schema=InstrumentationRegistry.getInstrumentation().context.assets.open("com.moveventory.app.data.InventoryDatabase/2.json").bufferedReader().use { com.google.gson.JsonParser.parseReader(it).asJsonObject.getAsJsonObject("database") }
        val path=context.getDatabasePath(name); path.parentFile!!.mkdirs(); val raw=android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(path,null)
        val project=BoxQr.newId(); val quote=BoxQr.newId()
        try {
            schema.getAsJsonArray("entities").forEach { value->val e=value.asJsonObject; val table=e["tableName"].asString
                raw.execSQL(e["createSql"].asString.replace("\${TABLE_NAME}",table)); e.getAsJsonArray("indices").forEach { raw.execSQL(it.asJsonObject["createSql"].asString.replace("\${TABLE_NAME}",table)) }
            }
            schema.getAsJsonArray("setupQueries").forEach { raw.execSQL(it.asString) }
            raw.execSQL("INSERT INTO Project VALUES(?,?,'',NULL,'GBP','0.00',0)",arrayOf(project,"Existing household"))
            raw.execSQL("INSERT INTO Quote VALUES(?,?,'Recorded mover','650.00','GBP','Transport')",arrayOf(quote,project))
            raw.execSQL("INSERT INTO QuotePayment VALUES(?,?,'150.00','GBP',0,1)",arrayOf(BoxQr.newId(),quote)); raw.version=2
        } finally { raw.close() }
        val migrated=Room.databaseBuilder(context,InventoryDatabase::class.java,name).build()
        try { val s=InventoryRepository(migrated).snapshot(); assertEquals("150.00",quotePaid(s.quotes.single(),s.operations.payments).toPlainString()); assertEquals(Planning(),s.planning)
            migrated.planning().save(ProjectPlan(project,notes="After migration")); assertEquals("After migration",migrated.planning().projectPlans().single().notes)
        } finally { migrated.close(); context.deleteDatabase(name) }
    }
    @Test fun legacyPasswordBackupWithoutPlanningStillRestores()=runBlocking {
        seed(); val original=repo.snapshot(); val json=com.google.gson.Gson().toJsonTree(original).asJsonObject.apply { remove("planning"); remove("operations") }
        val salt=ByteArray(16) { it.toByte() }; val iv=ByteArray(12) { (it+16).toByte() }; val magic="MVBACK01".toByteArray()
        val password="legacy fixture password".toCharArray(); val spec=javax.crypto.spec.PBEKeySpec(password,salt,210000,256)
        val key=javax.crypto.spec.SecretKeySpec(javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded,"AES"); spec.clearPassword()
        val cipher=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding").apply { init(javax.crypto.Cipher.ENCRYPT_MODE,key,javax.crypto.spec.GCMParameterSpec(128,iv)); updateAAD(magic) }
        val legacy=magic+salt+iv+cipher.doFinal(json.toString().toByteArray(Charsets.UTF_8))
        val decoded=Backup.decrypt(legacy,password); repo.restore(decoded); assertEquals(original.projects,repo.snapshot().projects); assertEquals(Planning(),decoded.planning)
    }
    @Test fun indexedFinderResolvesTenThousandBelongings()=runBlocking {
        val p=Project(name="Large fictional move"); val boxes=(1..1000).map { Box(projectId=p.id,code="BOX-"+it.toString().padStart(4,'0'),name="Household box $it") }
        val items=boxes.flatMapIndexed { index,b->(1..10).map { n->Item(boxId=b.id,name=if(index==522 && n==1) "Cafetera Élite 523" else "Belonging $index $n") } }
        val buildStart=System.nanoTime(); repo.restore(Snapshot(projects=listOf(p),boxes=boxes,items=items)); val buildMs=(System.nanoTime()-buildStart)/1000000
        val times=(1..10).map { val start=System.nanoTime(); val found=repo.dao.search(com.moveventory.app.domain.SearchText.query("cafetera elite 523")).toSet(); assertEquals(setOf(boxes[522].id),found); (System.nanoTime()-start)/1000000.0 }
        val output=java.io.File(context.getExternalFilesDir(null),"validation/finder-benchmark.json"); output.parentFile!!.mkdirs()
        output.writeText(com.google.gson.Gson().toJson(mapOf("boxes" to boxes.size,"belongings" to items.size,"rebuild_ms" to buildMs,"query_ms" to times,"device" to android.os.Build.MODEL,"api" to android.os.Build.VERSION.SDK_INT,"correctness" to "PASS","universal_performance_claim" to false)))
    }
}

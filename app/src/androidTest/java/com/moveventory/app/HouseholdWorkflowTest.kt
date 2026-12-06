package com.moveventory.app

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.moveventory.app.data.*
import com.moveventory.app.domain.BoxQr
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*

class HouseholdWorkflowTest {
    private val context get()=InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db:InventoryDatabase
    private lateinit var repo:InventoryRepository
    @Before fun setup() { db=Room.inMemoryDatabaseBuilder(context,InventoryDatabase::class.java).build(); repo=InventoryRepository(db,AttachmentCipher(context)) }
    @After fun close() { db.close() }
    @Test fun foreignStorageAndBoxRequestsLeaveLooseQuantitiesUntouched()=runBlocking {
        val p=Project(name="Move");val other=Project(name="Other");repo.dao.project(p);repo.dao.project(other)
        val loose=LooseItem(projectId=p.id,name="Chair",quantity=2);db.operations().loose(loose)
        val storage=StoragePlace(projectId=other.id,label="Private unit");repo.saveStorage(storage)
        val foreign=repo.createBox(other.id,"Foreign box","BOX","","",false,false,false)
        assertTrue(runCatching { repo.storeLoose(loose.id,storage.id) }.isFailure);assertTrue(runCatching { repo.boxLoose(loose.id,foreign.id,1) }.isFailure)
        assertEquals(2,repo.snapshot().operations.loose.single().quantity);assertTrue(repo.snapshot().planning.loosePlacements.isEmpty());assertTrue(repo.snapshot().items.isEmpty())
    }
    @Test fun storedLooseItemsRequireRetrievalAndKeepStructuredMetadataWhenReboxed()=runBlocking {
        val p=Project(name="Move"); repo.dao.project(p); val b=repo.createBox(p.id,"Kitchen","KIT","Kitchen","New kitchen",false,false,false)
        val item=Item(boxId=b.id,name="Mugs",quantity=4,category="Kitchen",tags="cups",description="Keep dry"); repo.saveItem(item)
        repo.savePlan(ItemPlan(item.id,"sets")); repo.saveItemOptions(ItemOptions(item.id,fragile=true,priority=true,value="12.50",condition="Good"))
        repo.unboxItem(item.id,3); val loose=repo.snapshot().operations.loose.single(); val plan=repo.snapshot().planning.loosePlans.single()
        assertEquals("sets",plan.unit); assertEquals("cups",plan.tags); assertEquals("Good",plan.condition); assertTrue(plan.fragile); assertTrue(plan.priority); assertEquals("Keep dry",loose.notes)
        val storage=StoragePlace(projectId=p.id,label="Unit A"); repo.saveStorage(storage); repo.storeLoose(loose.id,storage.id)
        val arrival=repo.snapshot().planning.loosePlacements.single().arrivedAt; repo.storeLoose(loose.id,storage.id); assertEquals(arrival,repo.snapshot().planning.loosePlacements.single().arrivedAt)
        assertTrue(runCatching { repo.boxLoose(loose.id,b.id,1) }.isFailure)
        repo.saveStorage(storage.copy(label="Renamed unit",archived=true)); repo.retrieveLoose(loose.id,"New kitchen")
        assertNotNull(repo.snapshot().planning.loosePlacements.single().retrievedAt); assertEquals("New kitchen",repo.snapshot().operations.loose.single().destination)
        assertTrue(runCatching { repo.storeLoose(loose.id,storage.id) }.isFailure)
        repo.boxLoose(loose.id,b.id,2); assertEquals(1,repo.snapshot().operations.loose.single().quantity)
        val boxed=repo.dao.contents(b.id).first { it.id!=item.id }; assertEquals(2,boxed.quantity); assertEquals("cups",boxed.tags)
        assertEquals("sets",repo.snapshot().planning.itemPlans.first { it.itemId==boxed.id }.unit)
        assertEquals("12.50",repo.snapshot().operations.itemOptions.first { it.itemId==boxed.id }.value)
        repo.boxLoose(loose.id,b.id,1); assertTrue(repo.snapshot().operations.loose.isEmpty()); assertTrue(repo.snapshot().planning.loosePlans.isEmpty()); assertTrue(repo.snapshot().planning.loosePlacements.isEmpty())
        assertEquals(4,repo.dao.contents(b.id).sumOf { it.quantity }); assertTrue(repo.dao.allTransfers().any { it.fromBoxId.isBlank() }); InventoryRepository.validateSnapshot(repo.snapshot())
    }
    @Test fun householdRoomsAreScopedAndCascadeWithoutErasingOtherAssignments()=runBlocking {
        val p=Project(name="Move"); val other=Project(name="Other"); repo.dao.project(p); repo.dao.project(other)
        val a=RoomRecord(projectId=p.id,name="Kitchen"); val b=RoomRecord(projectId=p.id,name="Bedroom"); val foreign=RoomRecord(projectId=other.id,name="Private")
        listOf(a,b,foreign).forEach { repo.dao.room(it) }; val member=HouseholdMember(projectId=p.id,name="Alex"); db.operations().member(member)
        repo.savePlan(MemberPlan(member.id,avatar="STAR",roomId=a.id,notes="Keep notes")); repo.saveMemberRooms(member.id,setOf(a.id,b.id))
        assertEquals(setOf(a.id,b.id),assignedRoomIds(repo.snapshot(),member.id)); assertEquals("Keep notes",repo.snapshot().planning.memberPlans.single().notes)
        assertTrue(runCatching { repo.saveMemberRooms(member.id,setOf(foreign.id)) }.isFailure); assertEquals(setOf(a.id,b.id),assignedRoomIds(repo.snapshot(),member.id))
        repo.removeRoom(a); assertEquals(setOf(b.id),assignedRoomIds(repo.snapshot(),member.id)); repo.saveMemberRooms(member.id,emptySet()); assertTrue(assignedRoomIds(repo.snapshot(),member.id).isEmpty())
    }
    @Test fun workflowsSurviveEncryptedRestoreAndProjectErasureCascades()=runBlocking {
        val p=Project(name="Move"); val keep=Project(name="Keep"); repo.dao.project(p); repo.dao.project(keep)
        val loose=LooseItem(projectId=p.id,name="Chair"); db.operations().loose(loose); val place=StoragePlace(projectId=p.id,label="Unit"); repo.saveStorage(place)
        repo.savePlan(LoosePlan(loose.id,condition="BEFORE",value="50",outcome="Donation planned")); repo.storeLoose(loose.id,place.id)
        val snapshot=repo.exportSnapshot(); val restored=Backup.decrypt(Backup.encrypt(snapshot,"a long fixture password".toCharArray()),"a long fixture password".toCharArray()); repo.restore(restored)
        assertEquals(snapshot.planning,repo.snapshot().planning)
        val bad=restored.copy(planning=restored.planning.copy(loosePlacements=listOf(LoosePlacement(loose.id,BoxQr.newId()))))
        assertTrue(runCatching { repo.restore(bad) }.isFailure); assertEquals(snapshot.planning,repo.snapshot().planning)
        repo.deleteProject(p.id); assertEquals(listOf(keep),repo.snapshot().projects); assertTrue(repo.snapshot().planning.loosePlacements.isEmpty())
    }
    @Test fun reviewedSupplyTasksAreIdempotentAndRejectInvalidBatchAtomically()=runBlocking {
        val p=Project(name="Move"); repo.dao.project(p); repo.addReviewedSupplyTasks(p.id,listOf("Tape","Moving boxes","Tape")); repo.addReviewedSupplyTasks(p.id,listOf("tape"))
        assertEquals(2,repo.snapshot().tasks.size); assertTrue(runCatching { repo.addReviewedSupplyTasks(p.id,listOf("Valid","")) }.isFailure); assertEquals(2,repo.snapshot().tasks.size)
    }
    @Test fun exifOrientationsPreserveCornerIdentityIncludingMirrors() {
        val bitmap=android.graphics.Bitmap.createBitmap(20,10,android.graphics.Bitmap.Config.ARGB_8888)
        for(y in 0 until 10) for(x in 0 until 20) bitmap.setPixel(x,y,if(x<10 && y<5) android.graphics.Color.RED else if(y<5) android.graphics.Color.GREEN else if(x<10) android.graphics.Color.BLUE else android.graphics.Color.YELLOW)
        val expected=listOf(android.graphics.Color.RED,android.graphics.Color.GREEN,android.graphics.Color.YELLOW,android.graphics.Color.BLUE,android.graphics.Color.RED,android.graphics.Color.BLUE,android.graphics.Color.YELLOW,android.graphics.Color.GREEN)
        try { for(orientation in 1..8) { val result=PhotoTools.orient(bitmap,orientation); try {
            assertEquals(if(orientation>=5) 10 else 20,result.width); assertEquals(if(orientation>=5) 20 else 10,result.height); assertEquals(expected[orientation-1],result.getPixel(1,1))
        } finally { if(result!==bitmap) result.recycle() } } } finally { bitmap.recycle() }
        val file=java.io.File.createTempFile("exif-fixture-",".jpg",context.cacheDir)
        try { val source=android.graphics.Bitmap.createBitmap(80,40,android.graphics.Bitmap.Config.ARGB_8888); source.eraseColor(android.graphics.Color.BLUE); file.writeBytes(PhotoTools.jpeg(source)); source.recycle()
            android.media.ExifInterface(file.path).apply { setAttribute(android.media.ExifInterface.TAG_ORIENTATION,"6"); saveAttributes() }
            val decoded=PhotoTools.decode(file); assertEquals(40,decoded.width); assertEquals(80,decoded.height); decoded.recycle()
        } finally { file.delete() }
    }
    @Test fun versionThreeMigrationPreservesLegacyRoomAndAddsWorkflowTables()=runBlocking {
        val name="household-v3-migration.db"; context.deleteDatabase(name)
        val schema=InstrumentationRegistry.getInstrumentation().context.assets.open("com.moveventory.app.data.InventoryDatabase/3.json").bufferedReader().use { com.google.gson.JsonParser.parseReader(it).asJsonObject.getAsJsonObject("database") }
        val path=context.getDatabasePath(name); path.parentFile!!.mkdirs(); val raw=android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(path,null)
        val project=BoxQr.newId();val room=BoxQr.newId();val member=BoxQr.newId()
        try { schema.getAsJsonArray("entities").forEach { value->val e=value.asJsonObject;val table=e["tableName"].asString;raw.execSQL(e["createSql"].asString.replace("\${TABLE_NAME}",table));e.getAsJsonArray("indices").forEach { raw.execSQL(it.asJsonObject["createSql"].asString.replace("\${TABLE_NAME}",table)) } };schema.getAsJsonArray("setupQueries").forEach { raw.execSQL(it.asString) }
            raw.execSQL("INSERT INTO Project VALUES(?,?,'',NULL,'GBP','0.00',0)",arrayOf(project,"Existing move"));raw.execSQL("INSERT INTO RoomRecord (id,projectId,name) VALUES(?,?,?)",arrayOf(room,project,"Kitchen"));raw.execSQL("INSERT INTO HouseholdMember (id,projectId,name) VALUES(?,?,?)",arrayOf(member,project,"Alex"));raw.execSQL("INSERT INTO MemberPlan (memberId,avatar,roomId,notes) VALUES(?,'STAR',?,'Keep notes')",arrayOf(member,room));raw.version=3
        } finally { raw.close() }
        val migrated=Room.databaseBuilder(context,InventoryDatabase::class.java,name).build()
        try { val r=InventoryRepository(migrated);val before=r.snapshot();assertEquals(setOf(room),assignedRoomIds(before,member));r.saveMemberRooms(member,setOf(room));assertEquals("Keep notes",r.snapshot().planning.memberPlans.single().notes)
            val json=com.google.gson.Gson().toJsonTree(before).asJsonObject;json["planning"].asJsonObject.apply { remove("memberRooms");remove("loosePlans");remove("loosePlacements") }
            val old=com.google.gson.Gson().fromJson(json,Snapshot::class.java);InventoryRepository.validateSnapshot(old);assertTrue(old.planning.loosePlans.isEmpty());assertEquals(setOf(room),assignedRoomIds(old,member))
        } finally { migrated.close();context.deleteDatabase(name) }
    }
}

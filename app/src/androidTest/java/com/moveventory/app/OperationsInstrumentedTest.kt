package com.moveventory.app

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.moveventory.app.data.*
import com.moveventory.app.domain.BoxQr
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*

class OperationsInstrumentedTest {
    private lateinit var db:InventoryDatabase
    private lateinit var repo:InventoryRepository
    private val context get()=InstrumentationRegistry.getInstrumentation().targetContext
    @Before fun setup() { db=Room.inMemoryDatabaseBuilder(context,InventoryDatabase::class.java).build(); repo=InventoryRepository(db,AttachmentCipher(context)) }
    @After fun close() { db.close() }
    private suspend fun box():Box { val p=Project(name="Test move"); repo.dao.project(p); return repo.createBox(p.id,"Kitchen","KIT","Old kitchen","Kitchen",false,false,false) }
    @Test fun shipmentReconcilesOnlyExpectedBoxesAndIsIdempotent()=runBlocking {
        val b=box(); val t=Shipment(projectId=b.projectId,label="First trip",destination="New home"); db.operations().shipment(t); repo.assign(t.id,b.id); repo.assign(t.id,b.id)
        assertEquals(1,reconcile(repo.snapshot(),t.id).notLoaded.size)
        assertTrue(runCatching { repo.recordShipment(t.id,b.id,true) }.isFailure)
        repo.recordShipment(t.id,b.id,false); repo.recordShipment(t.id,b.id,false)
        assertEquals(1,reconcile(repo.snapshot(),t.id).notDelivered.size)
        repo.depart(t.id); repo.arrive(t.id)
        assertEquals(0,reconcile(repo.snapshot(),t.id).delivered.size)
        repo.recordShipment(t.id,b.id,true); repo.recordShipment(t.id,b.id,true)
        assertEquals(1,reconcile(repo.snapshot(),t.id).delivered.size); assertEquals(2,repo.snapshot().movements.size)
        assertEquals(b.id,BoxQr.parse(BoxQr.create(repo.dao.boxById(b.id)!!.id)))
    }
    @Test fun paymentLedgerRejectsOverpaymentAndExcessRefundWithoutMutation()=runBlocking {
        val b=box(); val q=Quote(projectId=b.projectId,company="Mover",amount="100.00",currency="GBP",services="Transport"); repo.dao.quote(q)
        val p=QuotePayment(quoteId=q.id,amount="30.00",currency="GBP"); repo.recordPayment(p); repo.recordPayment(p)
        assertTrue(runCatching { repo.recordPayment(p.copy(id=BoxQr.newId(),amount="80.00")) }.isFailure)
        assertTrue(runCatching { repo.recordPayment(p.copy(id=BoxQr.newId(),amount="31.00",refund=true)) }.isFailure)
        assertTrue(runCatching { repo.recordPayment(p.copy(id=BoxQr.newId(),currency="EUR")) }.isFailure)
        repo.recordPayment(p.copy(id=BoxQr.newId(),amount="10.00",refund=true))
        assertEquals("20.00",quotePaid(q,repo.snapshot().operations.payments).toPlainString()); assertTrue(repo.snapshot().expenses.isEmpty())
    }
    @Test fun unpackingAndPartialTransferPreserveUnitCounts()=runBlocking {
        val a=box(); val b=repo.createBox(a.projectId,"Bedroom","BED","","",false,false,false)
        val i=Item(boxId=a.id,name="Plates",quantity=10); repo.saveItem(i); repo.markUnpacked(i,8); repo.transfer(i.id,b.id,4)
        val s=repo.snapshot(); assertEquals(8,s.operations.itemOptions.sumOf { it.unpacked }); assertEquals(10,s.items.sumOf { it.quantity })
        assertTrue(s.operations.itemOptions.all { option->option.unpacked<=s.items.single { it.id==option.itemId }.quantity })
        assertTrue(runCatching { repo.saveItem(repo.dao.itemById(i.id)!!.copy(quantity=1)) }.isFailure)
    }
    @Test fun attachmentsAuthenticateAndSurvivePasswordBackupRestore()=runBlocking {
        val b=box(); val bytes="%PDF-1.4 test private attachment".toByteArray()
        repo.addAttachment(b.projectId,b.id,"Document.pdf","application/pdf",bytes)
        val encrypted=repo.snapshot().operations.attachments.single().payload
        assertFalse(encrypted.contains("private")); assertArrayEquals(bytes,AttachmentCipher(context).decrypt(encrypted))
        val file=java.io.File(context.filesDir,"attachment-vault/"+encrypted.substringAfter(':')+".bin")
        val original=file.readBytes(); val corrupt=original.copyOf(); corrupt[corrupt.lastIndex]=(corrupt.last().toInt() xor 1).toByte(); file.writeBytes(corrupt)
        assertTrue(runCatching { AttachmentCipher(context).decrypt(encrypted) }.isFailure); file.writeBytes(original)
        val transport=repo.exportSnapshot(); assertFalse(transport.operations.attachmentsEncrypted)
        val archive=Backup.encrypt(transport,"a long backup password".toCharArray())
        repo.restore(Backup.decrypt(archive,"a long backup password".toCharArray()))
        assertArrayEquals(bytes,AttachmentCipher(context).decrypt(repo.snapshot().operations.attachments.single().payload))
        assertNotEquals(encrypted,repo.snapshot().operations.attachments.single().payload)
        assertTrue(runCatching { repo.addAttachment(b.projectId,b.id,"fake.png","image/png",bytes) }.isFailure)
        repo.deleteBox(b); assertTrue(repo.snapshot().operations.attachments.isEmpty())
    }
    @Test fun maximumSizeAttachmentUsesSmallRowsAndRestoresUnderDifferentDeviceKey()=runBlocking {
        val b=box(); val bytes=ByteArray(AttachmentCipher.MAX_FILE_BYTES) { (it%251).toByte() }; "%PDF-1.7".toByteArray().copyInto(bytes)
        repo.addAttachment(b.projectId,b.id,"Large document.pdf","application/pdf",bytes)
        val snapshot=repo.snapshot(); assertTrue(snapshot.operations.attachments.single().payload.length<100)
        val portable=repo.exportSnapshot(); val archive=Backup.encrypt(portable,"another long backup password".toCharArray())
        val alias="moveventory-test-key-"+BoxQr.newId(); val other=Room.inMemoryDatabaseBuilder(context,InventoryDatabase::class.java).build()
        val otherCipher=AttachmentCipher(context,alias); val otherRepo=InventoryRepository(other,otherCipher)
        try {
            otherRepo.restore(Backup.decrypt(archive,"another long backup password".toCharArray()))
            val restored=otherRepo.snapshot().operations.attachments.single()
            assertArrayEquals(bytes,otherCipher.decrypt(restored.payload))
            assertTrue(runCatching { AttachmentCipher(context).decrypt(restored.payload) }.isFailure)
        } finally {
            otherRepo.deleteAll(); other.close()
            java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null); deleteEntry(alias) }
            repo.deleteAll()
        }
    }
    @Test fun invalidOperationsRestoreIsAtomic()=runBlocking {
        val b=box(); val s=repo.snapshot(); val foreign=Shipment(projectId=BoxQr.newId(),label="Foreign trip")
        assertTrue(runCatching { repo.restore(s.copy(operations=Operations(shipments=listOf(foreign)))) }.isFailure)
        assertNotNull(repo.dao.boxById(b.id))
    }
    @Test fun versionOneDatabaseMigratesWithoutChangingBoxIdentity()=runBlocking {
        val name="operations-migration-test.db"; context.deleteDatabase(name)
        val schema=InstrumentationRegistry.getInstrumentation().context.assets.open("com.moveventory.app.data.InventoryDatabase/1.json").bufferedReader().use { com.google.gson.JsonParser.parseReader(it).asJsonObject.getAsJsonObject("database") }
        val path=context.getDatabasePath(name); path.parentFile!!.mkdirs()
        val raw=android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(path,null)
        val projectId=BoxQr.newId(); val boxId=BoxQr.newId()
        try {
            schema.getAsJsonArray("entities").forEach { value->val e=value.asJsonObject; val table=e["tableName"].asString
                raw.execSQL(e["createSql"].asString.replace("\${TABLE_NAME}",table))
                e.getAsJsonArray("indices").forEach { raw.execSQL(it.asJsonObject["createSql"].asString.replace("\${TABLE_NAME}",table)) }
            }
            schema.getAsJsonArray("setupQueries").forEach { raw.execSQL(it.asString) }
            raw.execSQL("INSERT INTO Project VALUES(?,?,'',NULL,'GBP','0.00',0)",arrayOf(projectId,"Existing move"))
            raw.execSQL("INSERT INTO Box VALUES(?,?,? ,?,'','Kitchen','','PACKED',0,0,0,'',1)",arrayOf(boxId,projectId,"KIT-001","Existing box"))
            raw.version=1
        } finally { raw.close() }
        val migrated=Room.databaseBuilder(context,InventoryDatabase::class.java,name).build()
        try { assertEquals(boxId,migrated.dao().boxById(boxId)!!.id); assertEquals("PACKED",migrated.dao().boxById(boxId)!!.status)
            migrated.operations().shipment(Shipment(projectId=projectId,label="New trip")); assertEquals(1,migrated.operations().shipments().size)
        } finally { migrated.close(); context.deleteDatabase(name) }
    }
}

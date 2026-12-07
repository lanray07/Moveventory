package com.moveventory.app

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.moveventory.app.billing.PremiumRequired
import com.moveventory.app.data.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class PremiumAccessInstrumentedTest {
    @Test fun deletedBillingCacheRejectsStaleWritesAcrossInstances() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val cache = com.moveventory.app.billing.BillingCache(context)
        val pending = com.moveventory.app.billing.CachedPurchase("disposable-user", "disposable-receipt", "invalid-fixture-token-never-an-entitlement", 1)
        val revision = cache.revision()
        com.moveventory.app.billing.BillingCache(context).clear()
        assertFalse(cache.write(pending, revision))
        assertNull(cache.read())
    }
    @Test fun freeBoxLimitIsTransactionalAndExistingRecordsRemainEditableAfterRevocation() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, InventoryDatabase::class.java).build()
        var premium = false
        val repo = InventoryRepository(db, AttachmentCipher(context)) { premium }
        try {
            val project = Project(name = "Billing limit fixture")
            repo.saveProject(project)
            repeat(20) { repo.createBox(project.id, "Box $it", "BOX", "", "", false, false, false) }
            assertThrows(PremiumRequired::class.java) { runBlocking { repo.createBox(project.id, "Blocked", "BOX", "", "", false, false, false) } }
            assertEquals(20, repo.snapshot().boxes.size)
            premium = true
            val extra = repo.createBox(project.id, "Premium record", "BOX", "", "", false, false, false)
            val second = Project(name = "Second move"); repo.saveProject(second)
            premium = false
            repo.saveBox(extra.copy(location = "Recorded location remains accessible"))
            repo.saveItem(Item(boxId = extra.id, name = "Existing belonging"))
            repo.saveProject(second.copy(name = "Editable after downgrade"))
            val snapshot = repo.exportSnapshot()
            assertEquals(21, snapshot.boxes.size); assertEquals(2, snapshot.projects.size)
            assertEquals("Recorded location remains accessible", snapshot.boxes.single { it.id == extra.id }.location)
            assertEquals("Existing belonging", snapshot.items.single().name)
            assertThrows(PremiumRequired::class.java) { runBlocking { repo.saveProject(Project(name = "Third move")) } }
        } finally { db.close() }
    }
}

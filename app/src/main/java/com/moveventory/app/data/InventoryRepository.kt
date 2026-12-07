package com.moveventory.app.data

import androidx.room.withTransaction
import com.moveventory.app.domain.*
import java.util.Locale

class InventoryRepository(val database: InventoryDatabase,val attachmentCipher:AttachmentCipher?=null,
    val premiumAccess: () -> Boolean = { false }) {
    val dao = database.dao()
    private suspend fun index(box: Box) {
        dao.clearIndex(box.id)
        val base = listOf(box.code, box.name, box.sourceRoom, box.destination, box.location, box.status, box.notes).joinToString(" ")
        val options=database.operations().itemOptions().associateBy { it.itemId }
        dao.index(listOf(SearchDocument(box.id, "", SearchText.index(base))) + dao.contents(box.id).map {
            SearchDocument(box.id, it.id, SearchText.index("$base ${it.name} ${it.category} ${it.tags} ${it.description} ${options[it.id]?.condition.orEmpty()}"))
        })
    }
    suspend fun saveBox(box: Box, new: Boolean = false, correction: Boolean = false) = database.withTransaction {
        require(box.name.isNotBlank() && box.name.length <= 160)
        require(Regex("[A-Z0-9][A-Z0-9-]{0,23}").matches(box.code))
        require(BoxQr.parse(BoxQr.create(box.id)) == box.id)
        require(box.status in BoxStatus.entries.map { it.name })
        if (new) {
            if (!com.moveventory.app.billing.PremiumPolicy.canCreateBox(premiumAccess(), dao.projectBoxes(box.projectId).count { it.status != "ARCHIVED" })) throw com.moveventory.app.billing.PremiumRequired()
            dao.box(box)
        } else {
            val old = requireNotNull(dao.boxById(box.id))
            if (old.status == "ARCHIVED" && box.status != "ARCHIVED" && !com.moveventory.app.billing.PremiumPolicy.canCreateBox(premiumAccess(), dao.projectBoxes(box.projectId).count { it.status != "ARCHIVED" })) throw com.moveventory.app.billing.PremiumRequired()
            require(old.projectId == box.projectId)
            require(MovementPolicy.allowed(old.status, box.status, correction))
            if (old.status != box.status || old.location != box.location)
                dao.movement(Movement(boxId = box.id, oldStatus = old.status, newStatus = box.status, location = box.location))
            dao.updateBox(box.copy(updatedAt = System.currentTimeMillis()))
        }
        index(box)
    }
    suspend fun createBox(projectId: String, name: String, prefix: String, source: String, destination: String,
        fragile: Boolean, heavy: Boolean, openFirst: Boolean): Box = database.withTransaction {
        val clean = prefix.trim().uppercase(Locale.ROOT)
        require(Regex("[A-Z0-9]{1,12}").matches(clean))
        val existing = dao.projectBoxes(projectId).map { it.code }.toSet()
        var n = 1
        while ("$clean-${n.toString().padStart(3, '0')}" in existing) n++
        val box = Box(projectId = projectId, code = "$clean-${n.toString().padStart(3, '0')}", name = name.trim(),
            sourceRoom = source.trim(), destination = destination.trim(), fragile = fragile, heavy = heavy, openFirst = openFirst)
        saveBox(box, true); box
    }
    suspend fun saveItem(item: Item) = database.withTransaction {
        require(item.name.isNotBlank() && item.name.length <= 160 && item.quantity in 1..1000000)
        val box = requireNotNull(dao.boxById(item.boxId))
        val previous = dao.itemById(item.id)
        require(previous == null || previous.boxId == item.boxId) { "Use the transfer workflow to change boxes" }
        val option=database.operations().itemOptions().find { it.itemId==item.id }
        require(option==null || item.quantity>=option.unpacked)
        dao.item(item); index(box)
    }
    suspend fun deleteItem(item: Item) = database.withTransaction {
        database.planning().attachmentPlans().filter { it.itemId==item.id }.forEach { database.planning().save(it.copy(itemId="")) }
        dao.deleteItem(item); dao.boxById(item.boxId)?.let { index(it) }
    }
    suspend fun saveItemOptions(options:ItemOptions)=database.withTransaction {
        val item=requireNotNull(dao.itemById(options.itemId)); require(options.unpacked in 0..item.quantity)
        if(options.value.isNotBlank()) Money.parse(options.value,options.currency); java.util.Currency.getInstance(options.currency)
        database.operations().itemOption(options); index(requireNotNull(dao.boxById(item.boxId)))
    }
    suspend fun deleteBox(box: Box) {
        val removed=database.withTransaction {
            val refs=database.operations().attachments().filter { it.boxId==box.id }.map { it.payload }
            val ids=dao.contents(box.id).map { it.id }.toSet()
            database.planning().attachmentPlans().filter { it.itemId in ids }.forEach { database.planning().save(it.copy(itemId="")) }
            dao.clearIndex(box.id); dao.deleteBox(box); refs
        }
        removed.forEach { attachmentCipher?.delete(it) }
    }
    suspend fun transfer(itemId: String, destinationId: String, quantity: Int) = database.withTransaction {
        val original = requireNotNull(dao.itemById(itemId))
        val from = requireNotNull(dao.boxById(original.boxId)); val to = requireNotNull(dao.boxById(destinationId))
        require(from.id != to.id && from.projectId == to.projectId && quantity in 1..original.quantity)
        if (quantity == original.quantity) dao.item(original.copy(boxId = to.id))
        else {
            dao.item(original.copy(quantity = original.quantity - quantity))
            val moved=original.copy(id = BoxQr.newId(), boxId = to.id, quantity = quantity)
            dao.item(moved)
            database.operations().itemOptions().find { it.itemId==original.id }?.let { option->
                // Move packed units first, preserving the total number already unpacked.
                val unpackedMoved=maxOf(0,option.unpacked-(original.quantity-quantity))
                database.operations().itemOption(option.copy(unpacked=option.unpacked-unpackedMoved))
                database.operations().itemOption(option.copy(itemId=moved.id,unpacked=unpackedMoved))
            }
        }
        dao.transfer(ItemTransfer(projectId = from.projectId, itemName = original.name, fromBoxId = from.id, toBoxId = to.id, quantity = quantity))
        index(from); index(to)
    }
    suspend fun snapshot(): Snapshot = database.withTransaction {
        Snapshot(dao.allProjects(), dao.allRooms(), dao.allBoxes(), dao.allItems(), dao.allMovements(), dao.allTransfers(), dao.allTasks(), dao.allExpenses(), dao.allQuotes(),database.operations().readAll(),database.planning().readAll())
    }
    suspend fun restore(snapshot: Snapshot) {
      val created=mutableListOf<String>(); val removed=mutableListOf<String>()
      try { database.withTransaction {
        validateSnapshot(snapshot)
        val operations=snapshot.operations
        val oldReferences=database.operations().attachments().map { it.payload }
        val restoredAttachments=operations.attachments.map { a ->
            val cipher=requireNotNull(attachmentCipher)
            val bytes=if(operations.attachmentsEncrypted) cipher.decrypt(a.payload) else android.util.Base64.decode(a.payload,android.util.Base64.NO_WRAP)
            try {
                require(AttachmentFiles.matches(bytes,a.mime))
                if(operations.attachmentsEncrypted && cipher.local(a.payload)) a
                else a.copy(payload=cipher.encrypt(bytes).also { created+=it })
            } finally { bytes.fill(0) }
        }
        removed+=oldReferences-restoredAttachments.map { it.payload }.toSet()
        AttachmentProvider.revokeAll(); dao.deleteAll(); dao.clearSearch()
        snapshot.projects.forEach { dao.project(it) }; snapshot.rooms.forEach { dao.room(it) }
        snapshot.boxes.forEach { dao.box(it) }; snapshot.items.forEach { dao.item(it) }
        snapshot.movements.forEach { dao.movement(it) }; snapshot.transfers.forEach { dao.transfer(it) }
        snapshot.tasks.forEach { dao.task(it) }; snapshot.expenses.forEach { dao.expense(it) }; snapshot.quotes.forEach { dao.quote(it) }
        database.operations().also { op ->
            operations.properties.forEach { op.property(it) }; operations.members.forEach { op.member(it) }; operations.storage.forEach { op.storage(it) }
            operations.shipments.forEach { op.shipment(it) }; operations.shipmentBoxes.forEach { op.assignment(it) }; operations.companies.forEach { op.company(it) }
            operations.payments.forEach { op.payment(it) }; restoredAttachments.forEach { op.attachment(it) }; operations.loose.forEach { op.loose(it) }
            operations.taskOptions.forEach { op.taskOption(it) }; operations.itemOptions.forEach { op.itemOption(it) }
        }
        restorePlanning(snapshot.planning)
        snapshot.boxes.forEach { index(it) }
      } } catch(error:Exception) { created.forEach { attachmentCipher?.delete(it) }; throw error }
      removed.forEach { attachmentCipher?.delete(it) }
    }
    companion object {
        fun validateSnapshot(s: Snapshot) {
            PlanningRules.validate(s)
            require(s.projects.size <= 1000 && s.boxes.size <= 100000 && s.items.size <= 500000)
            fun unique(ids: List<String>) { require(ids.distinct().size == ids.size) }
            unique(s.projects.map { it.id }); unique(s.boxes.map { it.id }); unique(s.items.map { it.id })
            unique(s.rooms.map { it.id }); unique(s.movements.map { it.id }); unique(s.transfers.map { it.id })
            unique(s.tasks.map { it.id }); unique(s.expenses.map { it.id }); unique(s.quotes.map { it.id })
            val projects = s.projects.map { it.id }.toSet(); val boxes = s.boxes.associateBy { it.id }
            require(s.boxes.map { it.projectId to it.code }.distinct().size == s.boxes.size)
            s.projects.forEach { require(it.name.isNotBlank()); PlanningRules.date(it.movingDate); Money.parse(it.budget,it.currency); require(it.plannedBoxes == null || it.plannedBoxes > 0) }
            s.boxes.forEach { require(it.projectId in projects && it.name.isNotBlank()); BoxQr.create(it.id); require(it.status in BoxStatus.entries.map { status -> status.name }) }
            s.items.forEach { require(it.boxId in boxes && it.quantity in 1..1000000 && it.name.isNotBlank()) }
            s.rooms.forEach { require(it.projectId in projects) }; s.tasks.forEach { require(it.projectId in projects && it.title.isNotBlank()) }
            s.movements.forEach { require(it.boxId in boxes && it.newStatus in BoxStatus.entries.map { status -> status.name }) }
            s.transfers.forEach { require(it.projectId in projects && it.quantity > 0) }
            s.expenses.forEach { require(it.projectId in projects); Money.parse(it.amount,it.currency); java.util.Currency.getInstance(it.currency) }
            s.quotes.forEach { require(it.projectId in projects); Money.parse(it.amount,it.currency); java.util.Currency.getInstance(it.currency) }
            val o=s.operations; val quotes=s.quotes.associateBy { it.id }; val shipments=o.shipments.associateBy { it.id }
            unique(o.shipmentBoxes.map { it.shipmentId+":"+it.boxId }); unique(o.taskOptions.map { it.taskId }); unique(o.itemOptions.map { it.itemId })
            listOf(o.properties.map { it.id },o.members.map { it.id },o.storage.map { it.id },o.shipments.map { it.id },o.companies.map { it.id },o.payments.map { it.id },o.attachments.map { it.id },o.loose.map { it.id }).forEach { unique(it) }
            o.properties.forEach { require(it.projectId in projects && it.label.isNotBlank()) }; o.members.forEach { require(it.projectId in projects && it.name.isNotBlank()) }
            o.storage.forEach { require(it.projectId in projects && it.label.isNotBlank()); Money.parse(it.monthlyCost,it.currency); java.util.Currency.getInstance(it.currency) }
            o.shipments.forEach { require(it.projectId in projects && it.label.isNotBlank()); require(it.arrivedAt==null || (it.departedAt!=null && it.arrivedAt>=it.departedAt)) }
            o.shipmentBoxes.forEach { require(shipments[it.shipmentId]?.projectId==boxes[it.boxId]?.projectId && it.boxId in boxes); require(it.deliveredAt==null || (it.loadedAt!=null && it.deliveredAt>=it.loadedAt)) }
            o.companies.forEach { require(it.projectId in projects && it.name.isNotBlank()) }
            o.payments.forEach { require(it.quoteId in quotes && it.currency==quotes[it.quoteId]?.currency); require(Money.parse(it.amount,it.currency)>java.math.BigDecimal.ZERO) }
            s.quotes.forEach { val paid=quotePaid(it,o.payments); require(paid>=java.math.BigDecimal.ZERO && paid<=Money.parse(it.amount,it.currency)) }
            o.attachments.forEach { require(it.projectId in projects && (it.boxId==null || boxes[it.boxId]?.projectId==it.projectId)); require(it.payload.length<=10*1024*1024 && it.mime in setOf("application/pdf","image/jpeg","image/png","image/webp")) }
            o.loose.forEach { require(it.projectId in projects && it.quantity in 1..1000000 && it.name.isNotBlank()) }
            o.taskOptions.forEach { option-> require(option.relativeDays==null || option.relativeDays in -3650..3650); val task=requireNotNull(s.tasks.find { t->t.id==option.taskId }); require(option.memberId==null || o.members.any { it.id==option.memberId && it.projectId==task.projectId }) }
            o.itemOptions.forEach { value-> require(s.items.any { it.id==value.itemId && value.unpacked in 0..it.quantity }); if(value.value.isNotBlank()) Money.parse(value.value,value.currency); java.util.Currency.getInstance(value.currency) }
        }
    }
}

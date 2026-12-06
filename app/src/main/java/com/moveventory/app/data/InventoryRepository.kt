package com.moveventory.app.data

import androidx.room.withTransaction
import com.moveventory.app.domain.*
import java.util.Locale

class InventoryRepository(val database: InventoryDatabase) {
    val dao = database.dao()
    private suspend fun index(box: Box) {
        dao.clearIndex(box.id)
        val base = listOf(box.code, box.name, box.sourceRoom, box.destination, box.location, box.status, box.notes).joinToString(" ")
        dao.index(listOf(SearchDocument(box.id, "", SearchText.index(base))) + dao.contents(box.id).map {
            SearchDocument(box.id, it.id, SearchText.index("$base ${it.name} ${it.category} ${it.tags} ${it.description}"))
        })
    }
    suspend fun saveBox(box: Box, new: Boolean = false, correction: Boolean = false) = database.withTransaction {
        require(box.name.isNotBlank() && box.name.length <= 160)
        require(Regex("[A-Z0-9][A-Z0-9-]{0,23}").matches(box.code))
        require(BoxQr.parse(BoxQr.create(box.id)) == box.id)
        require(box.status in BoxStatus.entries.map { it.name })
        if (new) dao.box(box) else {
            val old = requireNotNull(dao.boxById(box.id))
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
        dao.item(item); index(box)
    }
    suspend fun deleteItem(item: Item) = database.withTransaction {
        dao.deleteItem(item); dao.boxById(item.boxId)?.let { index(it) }
    }
    suspend fun deleteBox(box: Box) = database.withTransaction { dao.clearIndex(box.id); dao.deleteBox(box) }
    suspend fun transfer(itemId: String, destinationId: String, quantity: Int) = database.withTransaction {
        val original = requireNotNull(dao.itemById(itemId))
        val from = requireNotNull(dao.boxById(original.boxId)); val to = requireNotNull(dao.boxById(destinationId))
        require(from.id != to.id && from.projectId == to.projectId && quantity in 1..original.quantity)
        if (quantity == original.quantity) dao.item(original.copy(boxId = to.id))
        else {
            dao.item(original.copy(quantity = original.quantity - quantity))
            dao.item(original.copy(id = BoxQr.newId(), boxId = to.id, quantity = quantity))
        }
        dao.transfer(ItemTransfer(projectId = from.projectId, itemName = original.name, fromBoxId = from.id, toBoxId = to.id, quantity = quantity))
        index(from); index(to)
    }
    suspend fun snapshot(): Snapshot = database.withTransaction {
        Snapshot(dao.allProjects(), dao.allRooms(), dao.allBoxes(), dao.allItems(), dao.allMovements(), dao.allTransfers(), dao.allTasks(), dao.allExpenses(), dao.allQuotes())
    }
    suspend fun restore(snapshot: Snapshot) = database.withTransaction {
        validateSnapshot(snapshot)
        dao.deleteAll(); dao.clearSearch()
        snapshot.projects.forEach { dao.project(it) }; snapshot.rooms.forEach { dao.room(it) }
        snapshot.boxes.forEach { dao.box(it) }; snapshot.items.forEach { dao.item(it) }
        snapshot.movements.forEach { dao.movement(it) }; snapshot.transfers.forEach { dao.transfer(it) }
        snapshot.tasks.forEach { dao.task(it) }; snapshot.expenses.forEach { dao.expense(it) }; snapshot.quotes.forEach { dao.quote(it) }
        snapshot.boxes.forEach { index(it) }
    }
    companion object {
        fun validateSnapshot(s: Snapshot) {
            require(s.projects.size <= 1000 && s.boxes.size <= 100000 && s.items.size <= 500000)
            fun unique(ids: List<String>) { require(ids.distinct().size == ids.size) }
            unique(s.projects.map { it.id }); unique(s.boxes.map { it.id }); unique(s.items.map { it.id })
            unique(s.rooms.map { it.id }); unique(s.movements.map { it.id }); unique(s.transfers.map { it.id })
            unique(s.tasks.map { it.id }); unique(s.expenses.map { it.id }); unique(s.quotes.map { it.id })
            val projects = s.projects.map { it.id }.toSet(); val boxes = s.boxes.associateBy { it.id }
            require(s.boxes.map { it.projectId to it.code }.distinct().size == s.boxes.size)
            s.projects.forEach { require(it.name.isNotBlank()); Money.parse(it.budget); require(it.plannedBoxes == null || it.plannedBoxes > 0) }
            s.boxes.forEach { require(it.projectId in projects && it.name.isNotBlank()); BoxQr.create(it.id); require(it.status in BoxStatus.entries.map { status -> status.name }) }
            s.items.forEach { require(it.boxId in boxes && it.quantity in 1..1000000 && it.name.isNotBlank()) }
            s.rooms.forEach { require(it.projectId in projects) }; s.tasks.forEach { require(it.projectId in projects && it.title.isNotBlank()) }
            s.movements.forEach { require(it.boxId in boxes && it.newStatus in BoxStatus.entries.map { status -> status.name }) }
            s.transfers.forEach { require(it.projectId in projects && it.quantity > 0) }
            s.expenses.forEach { require(it.projectId in projects); Money.parse(it.amount); java.util.Currency.getInstance(it.currency) }
            s.quotes.forEach { require(it.projectId in projects); Money.parse(it.amount); java.util.Currency.getInstance(it.currency) }
        }
    }
}

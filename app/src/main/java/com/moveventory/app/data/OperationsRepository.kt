package com.moveventory.app.data

import androidx.room.withTransaction
import com.moveventory.app.domain.Money
import java.math.BigDecimal

suspend fun OperationsDao.readAll()=Operations(properties(),members(),storage(),shipments(),shipmentBoxes(),companies(),payments(),attachments(),loose(),taskOptions(),itemOptions())

data class Reconciliation(val expected:List<Box>,val notLoaded:List<Box>,val notDelivered:List<Box>,val delivered:List<Box>)
fun reconcile(s:Snapshot,shipmentId:String):Reconciliation {
    val assignments=s.operations.shipmentBoxes.filter { it.shipmentId==shipmentId }
    val byId=s.boxes.associateBy { it.id }
    return Reconciliation(assignments.mapNotNull { byId[it.boxId] },assignments.filter { it.loadedAt==null }.mapNotNull { byId[it.boxId] },
        assignments.filter { it.loadedAt!=null && it.deliveredAt==null }.mapNotNull { byId[it.boxId] },assignments.filter { it.deliveredAt!=null }.mapNotNull { byId[it.boxId] })
}
fun quotePaid(quote:Quote,payments:List<QuotePayment>):BigDecimal = payments.filter { it.quoteId==quote.id }.fold(BigDecimal.ZERO) { total,p ->
    require(p.currency==quote.currency); total+(if(p.refund) Money.parse(p.amount,p.currency).negate() else Money.parse(p.amount,p.currency)) }

suspend fun InventoryRepository.recordPayment(payment:QuotePayment)=database.withTransaction {
    val quote=requireNotNull(dao.allQuotes().find { it.id==payment.quoteId })
    val existing=database.operations().payments()
    existing.find { it.id==payment.id }?.let { require(it==payment); return@withTransaction }
    require(payment.currency==quote.currency && Money.parse(payment.amount,payment.currency)>BigDecimal.ZERO)
    val paid=quotePaid(quote,existing+payment)
    require(paid>=BigDecimal.ZERO && paid<=Money.parse(quote.amount,quote.currency))
    database.operations().payment(payment)
}
suspend fun InventoryRepository.assign(shipmentId:String,boxId:String)=database.withTransaction {
    val shipment=requireNotNull(database.operations().shipments().find { it.id==shipmentId })
    val box=requireNotNull(dao.boxById(boxId)); require(box.projectId==shipment.projectId)
    if(database.operations().shipmentBoxes().none { it.shipmentId==shipmentId && it.boxId==boxId }) database.operations().assignment(ShipmentBox(shipmentId,boxId))
}
suspend fun InventoryRepository.recordShipment(shipmentId:String,boxId:String,delivery:Boolean)=database.withTransaction {
    val op=database.operations(); val assignment=requireNotNull(op.shipmentBoxes().find { it.shipmentId==shipmentId && it.boxId==boxId })
    val shipment=requireNotNull(op.shipments().find { it.id==shipmentId }); val box=requireNotNull(dao.boxById(boxId))
    require(shipment.projectId==box.projectId)
    if(delivery) {
        require(assignment.loadedAt!=null)
        if(assignment.deliveredAt==null) { op.assignment(assignment.copy(deliveredAt=System.currentTimeMillis())); saveBox(box.copy(status="DELIVERED",location=shipment.destination),correction=true) }
    } else if(assignment.loadedAt==null) { op.assignment(assignment.copy(loadedAt=System.currentTimeMillis())); saveBox(box.copy(status="LOADED"),correction=true) }
}
suspend fun InventoryRepository.placeInStorage(box:Box,storageId:String)=database.withTransaction {
    val storage=requireNotNull(database.operations().storage().find { it.id==storageId }); require(storage.projectId==box.projectId && !storage.archived)
    saveBox(box.copy(status="STORAGE",location=storage.label),correction=true)
}
suspend fun InventoryRepository.markUnpacked(item:Item,quantity:Int)=database.withTransaction {
    require(quantity in 0..item.quantity)
    val op=database.operations(); val old=op.itemOptions().find { it.itemId==item.id } ?: ItemOptions(item.id)
    op.itemOption(old.copy(unpacked=quantity))
    val box=requireNotNull(dao.boxById(item.boxId)); val all=dao.contents(box.id); val counts=op.itemOptions().associateBy { it.itemId }
    val status=if(all.all { (counts[it.id]?.unpacked ?: 0)==it.quantity }) "UNPACKED" else "UNPACKING"
    saveBox(box.copy(status=status),correction=true)
}

suspend fun InventoryRepository.depart(id:String)=database.withTransaction {
    val op=database.operations(); val trip=requireNotNull(op.shipments().find { it.id==id })
    if(trip.departedAt==null) op.shipment(trip.copy(departedAt=System.currentTimeMillis()))
}
suspend fun InventoryRepository.arrive(id:String)=database.withTransaction {
    val op=database.operations(); val trip=requireNotNull(op.shipments().find { it.id==id })
    require(trip.departedAt!=null)
    if(trip.arrivedAt==null) op.shipment(trip.copy(arrivedAt=System.currentTimeMillis()))
}

suspend fun InventoryRepository.renameRoom(room:RoomRecord,name:String)=database.withTransaction {
    require(name.isNotBlank() && name.length<=160)
    require(dao.allRooms().none { it.id!=room.id && it.projectId==room.projectId && it.name.equals(name,true) })
    dao.room(room.copy(name=name))
    dao.projectBoxes(room.projectId).filter { it.sourceRoom==room.name || it.destination==room.name }.forEach {
        saveBox(it.copy(sourceRoom=if(it.sourceRoom==room.name) name else it.sourceRoom,destination=if(it.destination==room.name) name else it.destination))
    }
}
suspend fun InventoryRepository.deleteMember(member:HouseholdMember)=database.withTransaction {
    val op=database.operations()
    op.taskOptions().filter { it.memberId==member.id }.forEach { op.taskOption(it.copy(memberId=null)) }
    database.planning().boxPlans().filter { it.memberId==member.id }.forEach { database.planning().save(it.copy(memberId="")) }
    op.deleteMember(member)
}
suspend fun InventoryRepository.saveStorage(value:StoragePlace)=database.withTransaction {
    require(value.label.isNotBlank() && value.label.length<=160)
    Money.parse(value.monthlyCost,value.currency)
    if(value.startDate.isNotBlank()) java.time.LocalDate.parse(value.startDate)
    if(value.endDate.isNotBlank()) { java.time.LocalDate.parse(value.endDate); require(value.startDate.isBlank() || value.endDate>=value.startDate) }
    val op=database.operations(); val existing=op.storage(); val old=existing.find { it.id==value.id }
    require(old==null || old.projectId==value.projectId)
    require(existing.none { it.id!=value.id && it.projectId==value.projectId && it.label.equals(value.label,true) })
    op.storage(value)
    if(old!=null && old.label!=value.label) dao.projectBoxes(value.projectId).filter { it.status=="STORAGE" && it.location==old.label }.forEach {
        saveBox(it.copy(location=value.label),correction=true)
    }
}

suspend fun InventoryRepository.deleteAttachment(value:Attachment) {
    val removed=database.withTransaction {
        val current=database.operations().attachments().find { it.id==value.id }
        current?.let { database.operations().deleteAttachment(it) }; current?.payload
    }
    removed?.let { attachmentCipher?.delete(it) }
}
suspend fun InventoryRepository.deleteAll() {
    val refs=database.withTransaction { val refs=database.operations().attachments().map { it.payload }; dao.deleteAll(); dao.clearSearch(); refs }
    refs.forEach { attachmentCipher?.delete(it) }
}
suspend fun InventoryRepository.cleanAttachmentVault()=database.withTransaction {
    attachmentCipher?.cleanExcept(database.operations().attachments().map { it.payload })
}

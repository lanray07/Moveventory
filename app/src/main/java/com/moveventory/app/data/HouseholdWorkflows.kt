package com.moveventory.app.data

import androidx.room.*
import com.moveventory.app.domain.Money

@Entity(primaryKeys=["memberId","roomId"],indices=[Index("roomId")],foreignKeys=[ForeignKey(entity=HouseholdMember::class,parentColumns=["id"],childColumns=["memberId"],onDelete=ForeignKey.CASCADE),ForeignKey(entity=RoomRecord::class,parentColumns=["id"],childColumns=["roomId"],onDelete=ForeignKey.CASCADE)])
data class MemberRoom(val memberId:String,val roomId:String)

@Entity(foreignKeys=[ForeignKey(entity=LooseItem::class,parentColumns=["id"],childColumns=["looseId"],onDelete=ForeignKey.CASCADE)])
data class LoosePlan(@PrimaryKey val looseId:String,val unit:String="",val category:String="",val tags:String="",val condition:String="",val value:String="",val currency:String="GBP",val fragile:Boolean=false,val priority:Boolean=false,val outcome:String="",val completedDate:String="")

@Entity(indices=[Index("storageId")],foreignKeys=[ForeignKey(entity=LooseItem::class,parentColumns=["id"],childColumns=["looseId"],onDelete=ForeignKey.CASCADE),ForeignKey(entity=StoragePlace::class,parentColumns=["id"],childColumns=["storageId"],onDelete=ForeignKey.CASCADE)])
data class LoosePlacement(@PrimaryKey val looseId:String,val storageId:String,val arrivedAt:Long=System.currentTimeMillis(),val retrievedAt:Long?=null)

fun assignedRoomIds(s:Snapshot,memberId:String):Set<String> = s.planning.memberRooms.filter { it.memberId==memberId }.map { it.roomId }.toSet().ifEmpty {
    s.planning.memberPlans.find { it.memberId==memberId }?.roomId?.takeIf { it.isNotBlank() }?.let { setOf(it) } ?: emptySet()
}

fun validateHouseholdWorkflows(s:Snapshot) {
    val p=s.planning
    require(p.memberRooms.distinct().size==p.memberRooms.size)
    p.memberRooms.forEach { link->val m=requireNotNull(s.operations.members.find { it.id==link.memberId }); require(s.rooms.any { it.id==link.roomId && it.projectId==m.projectId }) }
    require(p.loosePlans.map { it.looseId }.distinct().size==p.loosePlans.size)
    p.loosePlans.forEach { plan->require(s.operations.loose.any { it.id==plan.looseId }); require(plan.unit.length<=40)
        listOf(plan.category,plan.tags,plan.condition,plan.outcome).forEach { require(it.length<=4000) }
        java.util.Currency.getInstance(plan.currency); if(plan.value.isNotBlank()) Money.parse(plan.value,plan.currency)
        PlanningRules.date(plan.completedDate)
    }
    require(p.loosePlacements.map { it.looseId }.distinct().size==p.loosePlacements.size)
    p.loosePlacements.forEach { link->val loose=requireNotNull(s.operations.loose.find { it.id==link.looseId }); require(s.operations.storage.any { it.id==link.storageId && it.projectId==loose.projectId })
        require(link.arrivedAt>0 && (link.retrievedAt==null || link.retrievedAt>=link.arrivedAt)) }
}

suspend fun InventoryRepository.saveMemberRooms(memberId:String,roomIds:Set<String>)=database.withTransaction {
    val s=snapshot(); val old=s.planning.memberPlans.find { it.memberId==memberId } ?: MemberPlan(memberId)
    val next=s.planning.copy(memberRooms=s.planning.memberRooms.filter { it.memberId!=memberId }+roomIds.map { MemberRoom(memberId,it) },memberPlans=s.planning.memberPlans.filter { it.memberId!=memberId }+old.copy(roomId=""))
    require(s.operations.members.any { it.id==memberId }); PlanningRules.validate(s.copy(planning=next))
    database.planning().clearMemberRooms(memberId); database.planning().save(old.copy(roomId="")); roomIds.forEach { database.planning().save(MemberRoom(memberId,it)) }
}

suspend fun InventoryRepository.storeLoose(looseId:String,storageId:String)=database.withTransaction {
    val s=snapshot(); val loose=requireNotNull(s.operations.loose.find { it.id==looseId }); val storage=requireNotNull(s.operations.storage.find { it.id==storageId && it.projectId==loose.projectId && !it.archived })
    val old=s.planning.loosePlacements.find { it.looseId==looseId }
    // A duplicate confirmation does not rewrite the recorded arrival time.
    if(old?.retrievedAt==null && old?.storageId==storage.id) return@withTransaction
    require(old==null || old.retrievedAt!=null)
    database.planning().save(LoosePlacement(looseId,storage.id))
}

suspend fun InventoryRepository.retrieveLoose(looseId:String,destination:String)=database.withTransaction {
    require(destination.isNotBlank() && destination.length<=160)
    val loose=requireNotNull(database.operations().loose().find { it.id==looseId }); val placement=requireNotNull(database.planning().loosePlacements().find { it.looseId==looseId })
    require(placement.retrievedAt==null)
    database.planning().save(placement.copy(retrievedAt=maxOf(System.currentTimeMillis(),placement.arrivedAt)))
    database.operations().loose(loose.copy(destination=destination.trim()))
}

/** Explicit review creates a boxed record; an active storage placement must be retrieved first. */
suspend fun InventoryRepository.boxLoose(looseId:String,boxId:String,quantity:Int)=database.withTransaction {
    val s=snapshot(); val loose=requireNotNull(s.operations.loose.find { it.id==looseId }); val box=requireNotNull(s.boxes.find { it.id==boxId && it.projectId==loose.projectId && it.status!="ARCHIVED" })
    require(quantity in 1..loose.quantity && s.planning.loosePlacements.none { it.looseId==looseId && it.retrievedAt==null })
    val plan=s.planning.loosePlans.find { it.looseId==looseId } ?: LoosePlan(looseId,currency=s.projects.first { it.id==box.projectId }.currency)
    require(loose.disposition=="MOVE" || loose.disposition=="KEEP")
    val item=Item(boxId=box.id,name=loose.name,quantity=quantity,category=plan.category,tags=plan.tags,description=loose.notes)
    saveItem(item); saveItemOptions(ItemOptions(item.id,fragile=plan.fragile,priority=plan.priority,value=plan.value,currency=plan.currency,condition=plan.condition)); savePlan(ItemPlan(item.id,plan.unit))
    if(quantity==loose.quantity) database.operations().deleteLoose(loose) else database.operations().loose(loose.copy(quantity=loose.quantity-quantity))
    dao.transfer(ItemTransfer(projectId=box.projectId,itemName=item.name,fromBoxId="",toBoxId=box.id,quantity=quantity))
}

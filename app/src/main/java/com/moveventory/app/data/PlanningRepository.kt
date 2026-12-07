package com.moveventory.app.data

import androidx.room.withTransaction
import com.moveventory.app.domain.*
import java.math.BigDecimal
import java.time.LocalDate

object PlanningRules {
    val priorities=listOf("OPEN_FIRST","ESSENTIAL","SAME_DAY","FIRST_WEEK","STANDARD","LONG_TERM")
    val stages=listOf("PLANNING","PACKING","READY","LOADED","IN_TRANSIT","DELIVERED","UNPACKING","COMPLETED")
    val categories=listOf("REMOVALS","SUPPLIES","DECLUTTER","ADDRESS","UTILITIES","BROADBAND","INSURANCE","CLEANING","KEYS","HANDOVER","PACKING","LOADING","DELIVERY","UNPACKING","STORAGE","OTHER")
    fun date(value:String) { if(value.isNotBlank()) LocalDate.parse(value) }
    fun decimal(value:String) { if(value.isNotBlank()) require(Regex("[0-9]{1,7}(\\.[0-9]{1,3})?").matches(value) && BigDecimal(value)>BigDecimal.ZERO) }
    fun validate(s:Snapshot) {
        val p=s.planning
        validateHouseholdWorkflows(s)
        fun <T> unique(values:List<T>,key:(T)->String) { require(values.map(key).distinct().size==values.size) }
        fun project(id:String)=requireNotNull(s.projects.find { it.id==id }).id
        fun company(id:String,pid:String) { require(id.isEmpty() || s.operations.companies.any { it.id==id && it.projectId==pid }) }
        fun room(id:String,pid:String) { require(id.isEmpty() || s.rooms.any { it.id==id && it.projectId==pid }) }
        fun member(id:String,pid:String) { require(id.isEmpty() || s.operations.members.any { it.id==id && it.projectId==pid }) }
        unique(p.projectPlans) { it.projectId }; unique(p.roomPlans) { it.roomId }; unique(p.boxPlans) { it.boxId }; unique(p.itemPlans) { it.itemId }
        unique(p.taskPlans) { it.taskId }; unique(p.quotePlans) { it.quoteId }; unique(p.expensePlans) { it.expenseId }; unique(p.companyPlans) { it.companyId }
        unique(p.memberPlans) { it.memberId }; unique(p.attachmentPlans) { it.attachmentId }; unique(p.storagePlans) { it.storageId }
        p.projectPlans.forEach { val pid=project(it.projectId); date(it.packingStart); date(it.completionDate); require(it.stage in stages && it.reminder in listOf("OFF","ON")); company(it.companyId,pid)
            require(it.packingStart.isBlank() || it.completionDate.isBlank() || it.packingStart<=it.completionDate) }
        p.roomPlans.forEach { plan->val r=requireNotNull(s.rooms.find { it.id==plan.roomId }); require(plan.propertyId.isBlank() || s.operations.properties.any { it.id==plan.propertyId && it.projectId==r.projectId })
            require(plan.plannedBoxes.isBlank() || plan.plannedBoxes.toIntOrNull() in 1..1000000); require(plan.colour in listOf("TEAL","SLATE","SAND","BLUE","PLUM")); require(plan.icon in listOf("ROOM","KITCHEN","BEDROOM","BATHROOM","OFFICE","GARAGE","GARDEN")) }
        p.boxPlans.forEach { plan->val b=requireNotNull(s.boxes.find { it.id==plan.boxId }); listOf(plan.length,plan.width,plan.height,plan.weight).forEach { decimal(it) }; date(plan.packingDate)
            require(plan.lengthUnit in listOf("cm","in") && plan.weightUnit in listOf("kg","lb") && plan.priority in priorities); member(plan.memberId,b.projectId) }
        p.itemPlans.forEach { plan->require(s.items.any { it.id==plan.itemId }); require(plan.unit.length<=40) }
        p.taskPlans.forEach { plan->val t=requireNotNull(s.tasks.find { it.id==plan.taskId }); require(plan.category in categories && plan.priority in priorities); room(plan.roomId,t.projectId) }
        p.quotePlans.forEach { plan->val q=requireNotNull(s.quotes.find { it.id==plan.quoteId }); company(plan.companyId,q.projectId); require(plan.reminder in listOf("OFF","ON")); listOf(plan.quoteDate,plan.expiryDate,plan.movingDate).forEach { date(it) }
            require(plan.quoteDate.isBlank() || plan.expiryDate.isBlank() || plan.quoteDate<=plan.expiryDate)
            if(plan.deposit.isNotBlank()) require(Money.parse(plan.deposit,q.currency)<=Money.parse(q.amount,q.currency))
            if(plan.additionalCharges.isNotBlank()) Money.parse(plan.additionalCharges,q.currency)
            require(listOf(plan.packing,plan.loading,plan.unloading,plan.dismantling,plan.reassembly,plan.storage,plan.materials).all { it in listOf("UNKNOWN","YES","NO") }) }
        p.expensePlans.forEach { plan->require(s.expenses.any { it.id==plan.expenseId }); date(plan.date); require(plan.category in categories) }
        p.companyPlans.forEach { plan->require(s.operations.companies.any { it.id==plan.companyId }); require(plan.booking in listOf("UNDECIDED","CONTACTED","BOOKED","CANCELLED")) }
        p.memberPlans.forEach { plan->val m=requireNotNull(s.operations.members.find { it.id==plan.memberId }); room(plan.roomId,m.projectId); require(plan.avatar in listOf("PERSON","STAR","HOME","LEAF")) }
        p.attachmentPlans.forEach { plan->val a=requireNotNull(s.operations.attachments.find { it.id==plan.attachmentId }); date(plan.expiryDate); require(plan.reminder in listOf("OFF","ON"))
            require(plan.itemId.isEmpty() || s.items.any { it.id==plan.itemId && s.boxes.any { b->b.id==it.boxId && b.projectId==a.projectId } })
            require(plan.quoteId.isEmpty() || s.quotes.any { it.id==plan.quoteId && it.projectId==a.projectId })
            require(plan.expenseId.isEmpty() || s.expenses.any { it.id==plan.expenseId && it.projectId==a.projectId })
            require(plan.taskId.isEmpty() || s.tasks.any { it.id==plan.taskId && it.projectId==a.projectId })
            require(plan.storageId.isEmpty() || s.operations.storage.any { it.id==plan.storageId && it.projectId==a.projectId })
            require(plan.category in listOf("QUOTE","INVOICE","STORAGE","RECEIPT","INSURANCE","CHECKLIST","HANDOVER","DELIVERY","PHOTO","OTHER"))
            require(plan.condition in listOf("GENERAL","BEFORE","AFTER")) }
        p.storagePlans.forEach { plan->require(s.operations.storage.any { it.id==plan.storageId }); require(plan.reminder in listOf("OFF","ON")) }
        // Cap user-entered free text before it reaches backups and report layout.
        listOf(p.projectPlans,p.roomPlans,p.boxPlans,p.itemPlans,p.taskPlans,p.quotePlans,p.expensePlans,p.companyPlans,p.memberPlans,p.attachmentPlans,p.storagePlans).flatten().forEach {
            com.google.gson.Gson().toJsonTree(it).asJsonObject.entrySet().forEach { entry->require(!entry.value.isJsonNull && entry.value.asString.length<=4000) }
        }
    }
}

suspend fun InventoryRepository.restorePlanning(p:Planning) { database.planning().also { d->
    p.projectPlans.forEach { d.save(it) }; p.roomPlans.forEach { d.save(it) }; p.boxPlans.forEach { d.save(it) }; p.itemPlans.forEach { d.save(it) }
    p.taskPlans.forEach { d.save(it) }; p.quotePlans.forEach { d.save(it) }; p.expensePlans.forEach { d.save(it) }; p.companyPlans.forEach { d.save(it) }
    p.memberPlans.forEach { d.save(it) }; p.attachmentPlans.forEach { d.save(it) }; p.storagePlans.forEach { d.save(it) }; p.memberRooms.forEach { d.save(it) }; p.loosePlans.forEach { d.save(it) }; p.loosePlacements.forEach { d.save(it) }
} }

fun withPlan(s:Snapshot,value:Any):Planning {
    val p=s.planning
    fun <T> replace(list:List<T>,new:T,key:(T)->String)=list.filter { key(it)!=key(new) }+new
    val next=when(value) {
        is ProjectPlan->p.copy(projectPlans=replace(p.projectPlans,value){it.projectId}); is RoomPlan->p.copy(roomPlans=replace(p.roomPlans,value){it.roomId})
        is BoxPlan->p.copy(boxPlans=replace(p.boxPlans,value){it.boxId}); is ItemPlan->p.copy(itemPlans=replace(p.itemPlans,value){it.itemId})
        is TaskPlan->p.copy(taskPlans=replace(p.taskPlans,value){it.taskId}); is QuotePlan->p.copy(quotePlans=replace(p.quotePlans,value){it.quoteId})
        is ExpensePlan->p.copy(expensePlans=replace(p.expensePlans,value){it.expenseId}); is CompanyPlan->p.copy(companyPlans=replace(p.companyPlans,value){it.companyId})
        is MemberPlan->p.copy(memberPlans=replace(p.memberPlans,value){it.memberId}); is AttachmentPlan->p.copy(attachmentPlans=replace(p.attachmentPlans,value){it.attachmentId})
        is StoragePlan->p.copy(storagePlans=replace(p.storagePlans,value){it.storageId}); is LoosePlan->p.copy(loosePlans=replace(p.loosePlans,value){it.looseId}); else->throw IllegalArgumentException()
    }
    return next
}
suspend fun InventoryRepository.savePlan(value:Any)=database.withTransaction {
    val s=snapshot(); val next=withPlan(s,value); PlanningRules.validate(s.copy(planning=next)); database.planning().also { d->when(value) {
        is ProjectPlan->d.save(value); is RoomPlan->d.save(value); is BoxPlan->d.save(value); is ItemPlan->d.save(value); is TaskPlan->d.save(value); is QuotePlan->d.save(value); is ExpensePlan->d.save(value); is CompanyPlan->d.save(value); is MemberPlan->d.save(value); is AttachmentPlan->d.save(value); is StoragePlan->d.save(value); is LoosePlan->d.save(value); else->error("Unsupported planning record")
    } }
}

suspend fun InventoryRepository.deleteProject(id:String) {
    val refs=database.withTransaction { val p=requireNotNull(dao.allProjects().find { it.id==id }); val boxes=dao.projectBoxes(id)
        val refs=database.operations().attachments().filter { it.projectId==id }.map { it.payload }
        boxes.forEach { dao.clearIndex(it.id) }; dao.deleteProject(p); refs }
    refs.forEach { attachmentCipher?.delete(it) }
}

suspend fun InventoryRepository.duplicateProject(id:String,name:String):Project=database.withTransaction {
    require(name.isNotBlank() && name.length<=100)
    val s=snapshot(); val original=requireNotNull(s.projects.find { it.id==id }); val p=original.copy(id=BoxQr.newId(),name=name.trim(),movingDate="",archived=false)
    if (!com.moveventory.app.billing.PremiumPolicy.canCreateProject(premiumAccess(), s.projects.count { !it.archived })) throw com.moveventory.app.billing.PremiumRequired()
    dao.project(p)
    // Structure only: no belongings, money, private documents, history or delivery confirmations.
    val roomIds=mutableMapOf<String,String>()
    s.rooms.filter { it.projectId==id }.forEach { old->val r=old.copy(id=BoxQr.newId(),projectId=p.id); roomIds[old.id]=r.id; dao.room(r)
        s.planning.roomPlans.find { it.roomId==old.id }?.let { database.planning().save(it.copy(roomId=r.id,propertyId="",checklist=it.checklist.lines().joinToString("\n") { line->line.removePrefix("[x] ") })) } }
    s.tasks.filter { it.projectId==id }.forEach { old->val t=old.copy(id=BoxQr.newId(),projectId=p.id,done=false,dueDate=""); dao.task(t)
        s.operations.taskOptions.find { it.taskId==old.id }?.let { database.operations().taskOption(it.copy(taskId=t.id,reminder=false,memberId=null)) }
        s.planning.taskPlans.find { it.taskId==old.id }?.let { database.planning().save(it.copy(taskId=t.id,roomId=roomIds[it.roomId].orEmpty())) } }
    s.boxes.filter { it.projectId==id && it.status!="ARCHIVED" }.forEach { old->val b=old.copy(id=BoxQr.newId(),projectId=p.id,status="PLANNED",location="",updatedAt=System.currentTimeMillis()); saveBox(b,new=true)
        s.planning.boxPlans.find { it.boxId==old.id }?.let { database.planning().save(it.copy(boxId=b.id,packingDate="",memberId="")) } }
    p
}

suspend fun InventoryRepository.removeRoom(room:RoomRecord)=database.withTransaction {
    // Keep inventory and QR identities; clear textual assignments rather than deleting boxes.
    dao.projectBoxes(room.projectId).filter { it.sourceRoom==room.name || it.destination==room.name }.forEach {
        saveBox(it.copy(sourceRoom=if(it.sourceRoom==room.name) "" else it.sourceRoom,destination=if(it.destination==room.name) "" else it.destination)) }
    database.planning().taskPlans().filter { it.roomId==room.id }.forEach { database.planning().save(it.copy(roomId="")) }
    database.planning().memberPlans().filter { it.roomId==room.id }.forEach { database.planning().save(it.copy(roomId="")) }
    dao.deleteRoom(room)
}

suspend fun InventoryRepository.markBoxUnpacked(id:String)=database.withTransaction {
    val b=requireNotNull(dao.boxById(id)); dao.contents(id).forEach { markUnpacked(it,it.quantity) }; saveBox(b.copy(status="UNPACKED"),correction=true)
}

suspend fun InventoryRepository.duplicateTask(id:String)=database.withTransaction {
    val s=snapshot(); val old=requireNotNull(s.tasks.find { it.id==id }); val task=old.copy(id=BoxQr.newId(),done=false)
    dao.task(task); s.operations.taskOptions.find { it.taskId==id }?.let { database.operations().taskOption(it.copy(taskId=task.id,reminder=false)) }
    s.planning.taskPlans.find { it.taskId==id }?.let { database.planning().save(it.copy(taskId=task.id)) }
}

/** Merge requires exact descriptive, unit, condition, value and handling metadata. */
fun compatibleItems(s:Snapshot,a:Item,b:Item):Boolean {
    if(a.id==b.id || a.boxId!=b.boxId || a.copy(id=b.id,quantity=b.quantity)!=b || a.quantity.toLong()+b.quantity>1000000) return false
    val ao=s.operations.itemOptions.find { it.itemId==a.id } ?: ItemOptions(a.id); val bo=s.operations.itemOptions.find { it.itemId==b.id } ?: ItemOptions(b.id)
    return ao.copy(itemId=b.id,unpacked=bo.unpacked)==bo && s.planning.itemPlans.find { it.itemId==a.id }?.unit.orEmpty()==s.planning.itemPlans.find { it.itemId==b.id }?.unit.orEmpty()
}
suspend fun InventoryRepository.mergeItems(sourceId:String,targetId:String)=database.withTransaction {
    require(sourceId!=targetId); val s=snapshot(); val a=requireNotNull(dao.itemById(sourceId)); val b=requireNotNull(dao.itemById(targetId))
    require(compatibleItems(s,a,b))
    val ao=s.operations.itemOptions.find { it.itemId==a.id } ?: ItemOptions(a.id); val bo=s.operations.itemOptions.find { it.itemId==b.id } ?: ItemOptions(b.id)
    require(ao.copy(itemId=b.id,unpacked=bo.unpacked)==bo)
    require((s.planning.itemPlans.find { it.itemId==a.id }?.unit ?: "")== (s.planning.itemPlans.find { it.itemId==b.id }?.unit ?: ""))
    s.planning.attachmentPlans.filter { it.itemId==a.id }.forEach { database.planning().save(it.copy(itemId=b.id)) }
    dao.deleteItem(a); saveItem(b.copy(quantity=a.quantity+b.quantity)); database.operations().itemOption(bo.copy(unpacked=ao.unpacked+bo.unpacked))
    val box=requireNotNull(dao.boxById(b.boxId)); dao.transfer(ItemTransfer(projectId=box.projectId,itemName=a.name,fromBoxId=box.id,toBoxId=box.id,quantity=a.quantity))
}

suspend fun InventoryRepository.unboxItem(id:String,quantity:Int)=database.withTransaction {
    val s=snapshot(); val item=requireNotNull(dao.itemById(id)); val b=requireNotNull(dao.boxById(item.boxId)); require(quantity in 1..item.quantity)
    val loose=LooseItem(projectId=b.projectId,name=item.name,quantity=quantity,destination=b.destination,notes=item.description)
    val options=s.operations.itemOptions.find { it.itemId==id } ?: ItemOptions(id)
    database.operations().loose(loose)
    savePlan(LoosePlan(loose.id,unit=s.planning.itemPlans.find { it.itemId==id }?.unit.orEmpty(),category=item.category,tags=item.tags,condition=options.condition,value=options.value,currency=options.currency,fragile=options.fragile,priority=options.priority))
    // Retain linked condition photos as box documents when the source record is removed.
    if(quantity==item.quantity) { s.planning.attachmentPlans.filter { it.itemId==id }.forEach { database.planning().save(it.copy(itemId="")) }; deleteItem(item) }
    else { val o=s.operations.itemOptions.find { it.itemId==id }; if(o!=null) database.operations().itemOption(o.copy(unpacked=minOf(o.unpacked,item.quantity-quantity))); saveItem(item.copy(quantity=item.quantity-quantity)) }
    dao.transfer(ItemTransfer(projectId=b.projectId,itemName=item.name,fromBoxId=b.id,toBoxId="",quantity=quantity))
}

suspend fun InventoryRepository.saveQuote(q:Quote)=database.withTransaction {
    require(q.company.isNotBlank()); Money.parse(q.amount,q.currency); java.util.Currency.getInstance(q.currency)
    val old=dao.allQuotes().find { it.id==q.id }; val paid=if(old==null) BigDecimal.ZERO else quotePaid(old,database.operations().payments())
    require(old==null || (old.projectId==q.projectId && (old.currency==q.currency || database.operations().payments().none { it.quoteId==q.id })))
    require(Money.parse(q.amount,q.currency)>=paid)
    val s=snapshot(); PlanningRules.validate(s.copy(quotes=s.quotes.filter { it.id!=q.id }+q)); dao.quote(q)
}
suspend fun InventoryRepository.saveExpense(e:Expense)=database.withTransaction {
    require(e.title.isNotBlank()); Money.parse(e.amount,e.currency); java.util.Currency.getInstance(e.currency); dao.expense(e)
}
suspend fun InventoryRepository.removeExpense(e:Expense)=database.withTransaction {
    database.planning().attachmentPlans().filter { it.expenseId==e.id }.forEach { database.planning().save(it.copy(expenseId="")) }; dao.deleteExpense(e)
}
suspend fun InventoryRepository.removeQuote(q:Quote)=database.withTransaction {
    // Never erase payment history as a side effect of quotation cleanup.
    require(database.operations().payments().none { it.quoteId==q.id })
    database.planning().attachmentPlans().filter { it.quoteId==q.id }.forEach { database.planning().save(it.copy(quoteId="")) }; dao.deleteQuote(q)
}
suspend fun InventoryRepository.removeTask(t:MovingTask)=database.withTransaction {
    database.planning().attachmentPlans().filter { it.taskId==t.id }.forEach { database.planning().save(it.copy(taskId="")) }; dao.deleteTask(t)
}
suspend fun InventoryRepository.removeProperty(p:PropertyProfile)=database.withTransaction {
    database.planning().roomPlans().filter { it.propertyId==p.id }.forEach { database.planning().save(it.copy(propertyId="")) }; database.operations().deleteProperty(p)
}
suspend fun InventoryRepository.removeCompany(c:RemovalCompany)=database.withTransaction {
    database.planning().projectPlans().filter { it.companyId==c.id }.forEach { database.planning().save(it.copy(companyId="")) }
    database.planning().quotePlans().filter { it.companyId==c.id }.forEach { database.planning().save(it.copy(companyId="")) }; database.operations().deleteCompany(c)
}
suspend fun InventoryRepository.renameAttachment(id:String,name:String)=database.withTransaction {
    require(name.isNotBlank() && name.length<=160); val old=requireNotNull(database.operations().attachments().find { it.id==id }); database.operations().attachment(old.copy(name=name.trim()))
}
suspend fun InventoryRepository.replaceAttachment(id:String,name:String,mime:String,bytes:ByteArray) {
    require(name.isNotBlank() && AttachmentFiles.matches(bytes,mime)); val cipher=requireNotNull(attachmentCipher)
    val reference=cipher.encrypt(bytes)
    val old=try { database.withTransaction { val old=requireNotNull(database.operations().attachments().find { it.id==id }); AttachmentProvider.revoke(id); database.operations().attachment(old.copy(name=name.take(160),mime=mime,payload=reference)); old.payload } }
    catch(error:Exception) { cipher.delete(reference); throw error }
    cipher.delete(old)
}

suspend fun InventoryRepository.saveProject(p:Project)=database.withTransaction {
    val s=snapshot()
    val old=s.projects.find { it.id==p.id }
    if (!p.archived && (old==null || old.archived) && !com.moveventory.app.billing.PremiumPolicy.canCreateProject(premiumAccess(), s.projects.count { !it.archived && it.id!=p.id })) throw com.moveventory.app.billing.PremiumRequired()
    InventoryRepository.validateSnapshot(s.copy(projects=s.projects.filter { it.id!=p.id }+p)); dao.project(p)
}

suspend fun InventoryRepository.duplicateBox(id:String)=database.withTransaction {
    val b=requireNotNull(dao.boxById(id)); val next=createBox(b.projectId,b.name,b.code.substringBefore('-'),b.sourceRoom,b.destination,b.fragile,b.heavy,b.openFirst)
    saveBox(next.copy(notes=b.notes)); database.planning().boxPlans().find { it.boxId==id }?.let { database.planning().save(it.copy(boxId=next.id,packingDate="")) }; next
}

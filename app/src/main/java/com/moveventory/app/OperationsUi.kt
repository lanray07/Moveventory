@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.moveventory.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.moveventory.app.data.*
import com.moveventory.app.domain.Money
import java.math.BigDecimal

@Composable fun OperationsScreen(data:Snapshot, project:Project, vm:AppViewModel, activity:MainActivity, back:()->Unit) {
    androidx.activity.compose.BackHandler(onBack=back)
    val locale=appLocale()
    var section by remember { mutableStateOf("shipments") }
    var add by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Any?>(null) }
    var deleting by remember { mutableStateOf<Any?>(null) }
    var trip by remember { mutableStateOf<String?>(null) }
    var payment by remember { mutableStateOf<Quote?>(null) }
    var open by remember { mutableStateOf<Attachment?>(null) }
    var report by remember { mutableStateOf(false) }
    var reports by remember { mutableStateOf(false) }
    var roomsFor by remember { mutableStateOf<HouseholdMember?>(null) }; var stored by remember { mutableStateOf<StoragePlace?>(null) }
    val op=data.operations
    val sections=listOf("shipments" to tr(R.string.shipments),"storage" to tr(R.string.storage_places),"properties" to tr(R.string.properties),
        "members" to tr(R.string.household),"companies" to tr(R.string.contacts),"loose" to tr(R.string.loose_items),"payments" to tr(R.string.payments),"attachments" to tr(R.string.attachments))
    val records:List<Any> = when(section) {
        "shipments"->op.shipments.filter { it.projectId==project.id }; "storage"->op.storage.filter { it.projectId==project.id }
        "properties"->op.properties.filter { it.projectId==project.id }; "members"->op.members.filter { it.projectId==project.id }
        "companies"->op.companies.filter { it.projectId==project.id }; "loose"->op.loose.filter { it.projectId==project.id }
        "attachments"->op.attachments.filter { it.projectId==project.id }; else->data.quotes.filter { it.projectId==project.id }
    }
    LazyColumn(contentPadding=PaddingValues(22.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        item { TextButton(back) { Text(tr(R.string.back)) }; PageTitle(tr(R.string.operations),tr(R.string.operations_note))
            Choice(tr(R.string.operations),section,sections) { section=it }
            if(section !in listOf("payments","attachments")) Button({ editing=null; add=true }) { Text(tr(R.string.add)) }
            if(section=="attachments") { Text(tr(R.string.attachment_note)); Button({ activity.importAttachment(project.id) }) { Text(tr(R.string.add_attachment)) }; Button({ activity.takePhoto(project.id) }) { Text(tr(R.string.camera_photo)) }; Button({ activity.importPhoto(project.id) }) { Text(tr(R.string.gallery_photo)) } }
            if(section=="payments") Text(tr(R.string.payment_note))
        }
        if(records.isEmpty()) item { Text(tr(R.string.operations_empty)) }
        items(records) { record -> Panel {
            when(record) {
                is Shipment -> { Text(record.label,style=MaterialTheme.typography.titleLarge); Text(record.destination)
                    val counts=reconcile(data,record.id)
                    Text(tr(R.string.trip_counts,counts.expected.size,counts.notLoaded.size,counts.notDelivered.size,counts.delivered.size))
                    Button({ trip=record.id }) { Text(tr(R.string.expected_boxes)) }
                }
                is StoragePlace -> { Text(record.label,style=MaterialTheme.typography.titleLarge); Text("${record.provider} · ${record.unit}"); Text(moneyFormat(record.monthlyCost,record.currency)); Text("${record.startDate} — ${record.endDate}")
                    if(record.archived) Text(tr(R.string.status_ARCHIVED))
                    TextButton({ stored=record }) { Text(tr(R.string.storage_inventory)) }
                    data.boxes.filter { it.projectId==project.id && it.status=="STORAGE" && it.location==record.label }.forEach { b->TextButton({ vm.openedBox.value=b.id }) { Text("${b.code} · ${b.name}") } }
                }
                is PropertyProfile -> { Text(record.label,style=MaterialTheme.typography.titleLarge); Text(record.address) }
                is HouseholdMember -> {
                    val plan=data.planning.memberPlans.find { it.memberId==record.id } ?: MemberPlan(record.id)
                    Row { Icon(when(plan.avatar) { "STAR"->Icons.Outlined.Star; "HOME"->Icons.Outlined.Home; "LEAF"->Icons.Outlined.Park; else->Icons.Outlined.Person },optionLabel(plan.avatar)); Text(record.name,style=MaterialTheme.typography.titleLarge) }
                    data.rooms.filter { it.id in assignedRoomIds(data,record.id) }.forEach { Text(it.name) }; TextButton({ roomsFor=record }) { Text(tr(R.string.assigned_rooms)) }; if(plan.notes.isNotBlank()) Text(plan.notes)
                    data.planning.boxPlans.filter { it.memberId==record.id }.forEach { assigned->data.boxes.find { it.id==assigned.boxId }?.let { Text("${it.code} · ${it.name}") } }
                    val tasks=data.tasks.filter { task->data.operations.taskOptions.any { it.taskId==task.id && it.memberId==record.id } }; Text(tr(R.string.task_progress,tasks.count { it.done },tasks.size))
                }
                is RemovalCompany -> { Text(record.name,style=MaterialTheme.typography.titleLarge); Text(listOf(record.contact,record.phone,record.email,record.website,record.notes).filter { it.isNotBlank() }.joinToString("\n"))
                    data.planning.companyPlans.find { it.companyId==record.id }?.let { Text(optionLabel(it.booking)); if(it.address.isNotBlank()) Text(it.address); if(it.services.isNotBlank()) Text(it.services) }
                    data.quotes.filter { q->data.planning.quotePlans.any { it.quoteId==q.id && it.companyId==record.id } }.forEach { Text("${tr(R.string.quotes)}: ${moneyFormat(it.amount,it.currency)} · ${it.services}") }
                }
                is LooseItem -> { Text(record.name,style=MaterialTheme.typography.titleLarge); Text("${java.text.NumberFormat.getIntegerInstance(locale).format(record.quantity)} · ${record.destination}"); Text(dispositionText(record.disposition)); Text(record.notes); LooseDetails(record,data,vm) }
                is Quote -> { val paid=quotePaid(record,op.payments)
                    Text(record.company,style=MaterialTheme.typography.titleLarge); Text(moneyFormat(record.amount,record.currency))
                    Text(tr(R.string.paid_amount,moneyFormat(paid.toPlainString(),record.currency)))
                    Text(tr(R.string.outstanding_amount,moneyFormat((Money.parse(record.amount,record.currency)-paid).toPlainString(),record.currency)))
                    op.payments.filter { it.quoteId==record.id }.sortedBy { it.recordedAt }.forEach { p->Text("${tr(if(p.refund) R.string.refund else R.string.payment)} · ${moneyFormat(p.amount,p.currency)} · ${java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM,locale).format(java.util.Date(p.recordedAt))}") }
                    OutlinedButton({ payment=record }) { Text(tr(R.string.record_payment)) }
                }
                is Attachment -> { Text(record.name); Text(record.mime); TextButton({ open=record }) { Text(tr(R.string.open_attachment)) } }
            }
            if(record !is Quote) FlowRow {
                if(record !is Attachment) TextButton({ editing=record; add=true }) { Text(tr(R.string.edit)) }
                if(record !is Shipment && record !is StoragePlace) TextButton({ deleting=record }) { Text(tr(R.string.delete)) }
            }
        } }
        item { Panel { Text(tr(R.string.report_export),style=MaterialTheme.typography.titleLarge); OutlinedButton({ reports=true }) { Text(tr(R.string.report_export)) }; Text(tr(R.string.report_note)); OutlinedButton({ report=true }) { Text(tr(R.string.export_csv)) } } }
    }
    roomsFor?.let { AssignedRoomsDialog(it,data,vm) { roomsFor=null } }
    stored?.let { StoredInventoryDialog(it,data,vm) { stored=null } }
    if(report) Confirm(tr(R.string.export_csv),tr(R.string.report_note),{ report=false }) { activity.exportInventory(project.id); report=false }
    if(reports) ReportsDialog(data,project,activity) { reports=false }
    if(add) OperationForm(section,editing,project,vm) { add=false; editing=null }
    deleting?.let { record -> Confirm(tr(R.string.delete),tr(R.string.delete_record),{ deleting=null }) {
        vm.run { vm.repository.database.operations().also { dao-> when(record) {
            is PropertyProfile->vm.repository.removeProperty(record); is HouseholdMember->vm.repository.deleteMember(record); is RemovalCompany->vm.repository.removeCompany(record); is LooseItem->dao.deleteLoose(record); is Attachment->vm.repository.deleteAttachment(record)
        } } }; deleting=null
    } }
    open?.let { a->Confirm(tr(R.string.open_attachment),tr(R.string.open_attachment_note),{ open=null }) { activity.openAttachment(a); open=null } }
    trip?.let { id->data.operations.shipments.find { it.id==id }?.let { ShipmentDialog(data,it,vm,activity) { trip=null } } }
    payment?.let { q ->
        var amount by remember(q.id) { mutableStateOf("") }; var refund by remember(q.id) { mutableStateOf(false) }
        val paid=quotePaid(q,op.payments)
        val valid=runCatching { val value=Money.parse(amount,q.currency); val net=paid+if(refund) value.negate() else value; value>BigDecimal.ZERO && net>=BigDecimal.ZERO && net<=Money.parse(q.amount,q.currency) }.getOrDefault(false)
        FormDialog(tr(R.string.record_payment),{ payment=null },{ val entry=QuotePayment(quoteId=q.id,amount=Money.parse(amount,q.currency).toPlainString(),currency=q.currency,refund=refund); vm.run { vm.repository.recordPayment(entry) }; payment=null },valid=valid) {
            Text(tr(R.string.payment_note)); Field(tr(R.string.amount),amount,{ amount=it },true); Text(q.currency); Toggle(tr(R.string.refund),refund,{ refund=it }); if(amount.isNotBlank() && !valid) Text(tr(R.string.payment_balance_error))
        }
    }
}

@Composable private fun OperationForm(section:String, old:Any?, project:Project, vm:AppViewModel, close:()->Unit) {
    var name by remember { mutableStateOf(when(old) { is Shipment->old.label; is StoragePlace->old.label; is PropertyProfile->old.label; is HouseholdMember->old.name; is RemovalCompany->old.name; is LooseItem->old.name; else->"" }) }
    var detail by remember { mutableStateOf(when(old) { is Shipment->old.destination; is StoragePlace->old.provider; is PropertyProfile->old.address; is RemovalCompany->old.contact; is LooseItem->old.destination; else->"" }) }
    var amount by remember { mutableStateOf((old as? StoragePlace)?.monthlyCost ?: "0.00") }
    var currency by remember { mutableStateOf((old as? StoragePlace)?.currency ?: project.currency) }
    var unit by remember { mutableStateOf((old as? StoragePlace)?.unit ?: "") }
    var start by remember { mutableStateOf((old as? StoragePlace)?.startDate ?: "") }; var end by remember { mutableStateOf((old as? StoragePlace)?.endDate ?: "") }
    var notes by remember { mutableStateOf(when(old) { is StoragePlace->old.notes; is LooseItem->old.notes; is RemovalCompany->old.notes; else->"" }) }
    var phone by remember { mutableStateOf((old as? RemovalCompany)?.phone ?: "") }; var email by remember { mutableStateOf((old as? RemovalCompany)?.email ?: "") }; var website by remember { mutableStateOf((old as? RemovalCompany)?.website ?: "") }
    var quantity by remember { mutableStateOf(((old as? LooseItem)?.quantity ?: 1).toString()) }; var disposition by remember { mutableStateOf((old as? LooseItem)?.disposition ?: "MOVE") }
    var kind by remember { mutableStateOf((old as? PropertyProfile)?.kind ?: "DESTINATION") }
    var archived by remember { mutableStateOf((old as? StoragePlace)?.archived ?: false) }
    val valid=name.isNotBlank() && name.length<=160 && (section!="loose" || quantity.toIntOrNull() in 1..1000000) && (section!="storage" || runCatching { Money.parse(amount,currency); java.util.Currency.getInstance(currency); if(start.isNotBlank()) java.time.LocalDate.parse(start); if(end.isNotBlank()) { java.time.LocalDate.parse(end); require(start.isBlank() || end>=start) } }.isSuccess)
    FormDialog(tr(R.string.operations),close,{
        vm.run { vm.repository.database.operations().also { dao->when(section) {
            "shipments"->dao.shipment((old as? Shipment ?: Shipment(projectId=project.id,label=name)).copy(label=name.trim(),destination=detail.trim()))
            "storage"->vm.repository.saveStorage((old as? StoragePlace ?: StoragePlace(projectId=project.id,label=name)).copy(label=name.trim(),provider=detail,unit=unit,monthlyCost=Money.parse(amount,currency).toPlainString(),currency=currency,startDate=start,endDate=end,notes=notes,archived=archived))
            "properties"->dao.property((old as? PropertyProfile ?: PropertyProfile(projectId=project.id,label=name)).copy(label=name.trim(),address=detail,kind=kind))
            "members"->dao.member((old as? HouseholdMember ?: HouseholdMember(projectId=project.id,name=name)).copy(name=name.trim()))
            "companies"->dao.company((old as? RemovalCompany ?: RemovalCompany(projectId=project.id,name=name)).copy(name=name.trim(),contact=detail,phone=phone,email=email,website=website,notes=notes))
            "loose"->dao.loose((old as? LooseItem ?: LooseItem(projectId=project.id,name=name)).copy(name=name.trim(),quantity=quantity.toInt(),destination=detail,disposition=disposition,notes=notes))
        } } }; close()
    },valid=valid) {
        Field(tr(R.string.label_name),name,{ name=it })
        if(section!="members") Field(tr(when(section) { "properties"->R.string.address; "storage"->R.string.provider; "companies"->R.string.contact_name; else->R.string.destination }),detail,{ detail=it })
        if(section=="properties") Choice(tr(R.string.property_kind),kind,listOf("ORIGIN" to tr(R.string.origin),"DESTINATION" to tr(R.string.destination_property),"OTHER" to tr(R.string.other_property))) { kind=it }
        if(section=="storage") { Field(tr(R.string.storage_unit),unit,{ unit=it }); Field(tr(R.string.monthly_cost),amount,{ amount=it },true); Field(tr(R.string.currency),currency,{ currency=it.uppercase(java.util.Locale.ROOT) }); Field(tr(R.string.start_date),start,{ start=it }); Field(tr(R.string.end_date),end,{ end=it }); Toggle(tr(R.string.status_ARCHIVED),archived,{ archived=it }) }
        if(section=="companies") { Field(tr(R.string.phone),phone,{ phone=it }); Field(tr(R.string.email),email,{ email=it }); Field(tr(R.string.website),website,{ website=it }) }
        if(section=="loose") { Field(tr(R.string.quantity),quantity,{ quantity=it },true); Choice(tr(R.string.disposition),disposition,listOf("MOVE","DONATE","SELL","RECYCLE","KEEP").map { it to dispositionText(it) }) { disposition=it } }
        if(section in listOf("storage","companies","loose")) Field(tr(R.string.notes),notes,{ notes=it })
    }
}

@Composable private fun dispositionText(value:String)=tr(when(value) { "DONATE"->R.string.donate_item; "SELL"->R.string.sell_item; "RECYCLE"->R.string.recycle_item; "KEEP"->R.string.keep_item; else->R.string.move_item })

@Composable private fun ShipmentDialog(data:Snapshot, trip:Shipment, vm:AppViewModel, activity:MainActivity, close:()->Unit) {
    var confirmation by remember { mutableStateOf<Pair<Box,Boolean>?>(null) }
    var arrival by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest=close,title={ Text(trip.label) },confirmButton={ TextButton(close,modifier=Modifier.testTag("trip-close")) { Text(tr(R.string.back)) } },text={
        LazyColumn(verticalArrangement=Arrangement.spacedBy(12.dp)) {
            item { Text(trip.destination); Text(tr(R.string.assign_boxes)); Text(tr(R.string.trip_scan_note))
                OutlinedButton({ activity.scanTrip(trip.id) }) { Text(tr(R.string.scan_for_trip)) }
                var code by remember { mutableStateOf("") }
                Field(tr(R.string.box_code),code,{ code=it }); TextButton({ activity.reviewTripCode(trip.id,code) },enabled=code.isNotBlank()) { Text(tr(R.string.confirm_scan)) }
            }
            items(data.boxes.filter { it.projectId==trip.projectId && it.status!="ARCHIVED" },key={ it.id }) { box->
                val assignment=data.operations.shipmentBoxes.find { it.shipmentId==trip.id && it.boxId==box.id }
                Column { Row { Checkbox(assignment!=null,{ checked->if(checked) vm.run { vm.repository.assign(trip.id,box.id) } },enabled=assignment==null); Text("${box.code} · ${box.name}") }
                    if(assignment!=null) {
                        Text(tr(if(assignment.deliveredAt!=null) R.string.delivered_boxes else if(assignment.loadedAt!=null) R.string.not_delivered else R.string.not_loaded))
                        if(assignment.deliveredAt==null) OutlinedButton({ confirmation=box to (assignment.loadedAt!=null) }) { Text(tr(if(assignment.loadedAt==null) R.string.record_loading else R.string.record_delivery)) }
                    }
                }
            }
            item { if(trip.departedAt==null) OutlinedButton({ vm.run { vm.repository.depart(trip.id) } }) { Text(tr(R.string.depart_trip)) } else Text(tr(R.string.trip_departed))
                if(trip.arrivedAt==null) OutlinedButton({ arrival=true },enabled=trip.departedAt!=null) { Text(tr(R.string.arrive_trip)) } else Text(tr(R.string.trip_arrived)) }
        }
    })
    confirmation?.let { (box,delivery)->Confirm(box.code,tr(if(delivery) R.string.confirm_delivery else R.string.confirm_load),{ confirmation=null }) { vm.run { vm.repository.recordShipment(trip.id,box.id,delivery) }; confirmation=null } }
    if(arrival) Confirm(tr(R.string.arrive_trip),tr(R.string.trip_arrival_note),{ arrival=false }) { vm.run { vm.repository.arrive(trip.id) }; arrival=false }
}

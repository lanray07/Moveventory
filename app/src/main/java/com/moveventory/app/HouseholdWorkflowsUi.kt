package com.moveventory.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import com.moveventory.app.data.*

@Composable fun AssignedRoomsDialog(member:HouseholdMember,s:Snapshot,vm:AppViewModel,close:()->Unit) {
    var selected by remember(member.id) { mutableStateOf(assignedRoomIds(s,member.id)) }
    FormDialog(tr(R.string.assigned_rooms),close,{ val ids=selected; vm.run { vm.repository.saveMemberRooms(member.id,ids) }; close() }) {
        Text(member.name)
        s.rooms.filter { it.projectId==member.projectId }.forEach { room->Row(Modifier.fillMaxWidth().toggleable(room.id in selected,role=Role.Checkbox,onValueChange={ checked->selected=if(checked) selected+room.id else selected-room.id })) {
            Checkbox(room.id in selected,null); Text(room.name)
        } }
        if(s.rooms.none { it.projectId==member.projectId }) Text(tr(R.string.operations_empty))
    }
}

@Composable fun LooseDetails(item:LooseItem,s:Snapshot,vm:AppViewModel) {
    var details by remember { mutableStateOf(false) }; var store by remember { mutableStateOf(false) }; var retrieve by remember { mutableStateOf(false) }; var box by remember { mutableStateOf(false) }
    val plan=s.planning.loosePlans.find { it.looseId==item.id }
    val placement=s.planning.loosePlacements.find { it.looseId==item.id }
    val stored=placement!=null && placement.retrievedAt==null
    plan?.let { Text(listOf(it.unit,it.category,it.tags,it.condition).filter { it.isNotBlank() }.joinToString(" · "))
        if(it.value.isNotBlank()) Text(moneyFormat(it.value,it.currency))
        if(it.fragile) Text(tr(R.string.fragile)); if(it.priority) Text(tr(R.string.open_first))
        if(it.outcome.isNotBlank()) Text(it.outcome); if(it.completedDate.isNotBlank()) Text(it.completedDate)
    }
    placement?.let { link->
        Text(s.operations.storage.find { it.id==link.storageId }?.label.orEmpty())
        val date=java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM,java.text.DateFormat.SHORT,appLocale())
        Text("${tr(R.string.record_storage_arrival)}: ${date.format(java.util.Date(link.arrivedAt))}")
        link.retrievedAt?.let { Text("${tr(R.string.record_retrieval)}: ${date.format(java.util.Date(it))}") }
    }
    TextButton({ details=true }) { Text(tr(R.string.loose_metadata)) }
    if(stored) TextButton({ retrieve=true }) { Text(tr(R.string.record_retrieval)) }
    else {
        TextButton({ store=true }) { Text(tr(R.string.record_storage_arrival)) }
        if(item.disposition in listOf("MOVE","KEEP")) TextButton({ box=true }) { Text(tr(R.string.box_loose)) }
    }
    if(details) {
        val initial=plan ?: LoosePlan(item.id,currency=s.projects.first { it.id==item.projectId }.currency)
        var value by remember { mutableStateOf(initial) }
        val valid=runCatching { PlanningRules.validate(s.copy(planning=withPlan(s,value))) }.isSuccess
        FormDialog(tr(R.string.loose_metadata),{ details=false },{ val saved=value; vm.run { vm.repository.savePlan(saved) }; details=false },valid=valid) {
            Field(tr(R.string.plan_unit),value.unit,{ value=value.copy(unit=it) }); Field(tr(R.string.category),value.category,{ value=value.copy(category=it) })
            Field(tr(R.string.tags),value.tags,{ value=value.copy(tags=it) }); Field(tr(R.string.item_condition),value.condition,{ value=value.copy(condition=it) })
            Field(tr(R.string.item_value),value.value,{ value=value.copy(value=it) },true); Field(tr(R.string.currency),value.currency,{ value=value.copy(currency=it.uppercase(java.util.Locale.ROOT)) })
            Toggle(tr(R.string.fragile),value.fragile,{ value=value.copy(fragile=it) }); Toggle(tr(R.string.open_first),value.priority,{ value=value.copy(priority=it) })
            Field(tr(R.string.disposal_outcome),value.outcome,{ value=value.copy(outcome=it) }); Field(tr(R.string.disposal_completed),value.completedDate,{ value=value.copy(completedDate=it) })
        }
    }
    if(store) {
        var id by remember { mutableStateOf("") }; val places=s.operations.storage.filter { it.projectId==item.projectId && !it.archived }
        FormDialog(tr(R.string.record_storage_arrival),{ store=false },{ val storage=id; vm.run { vm.repository.storeLoose(item.id,storage) }; store=false },valid=places.any { it.id==id }) {
            Text(tr(R.string.storage_arrival_note)); Text(item.name); Choice(tr(R.string.storage_places),id,listOf("" to tr(R.string.unassigned))+places.map { it.id to it.label }) { id=it }
        }
    }
    if(retrieve) {
        var destination by remember { mutableStateOf(item.destination) }
        FormDialog(tr(R.string.record_retrieval),{ retrieve=false },{ val label=destination; vm.run { vm.repository.retrieveLoose(item.id,label) }; retrieve=false },valid=destination.isNotBlank() && destination.length<=160) {
            Text(tr(R.string.retrieval_note)); Text(item.name); Field(tr(R.string.destination),destination,{ destination=it })
        }
    }
    if(box) {
        var id by remember { mutableStateOf("") }; var quantity by remember { mutableStateOf(item.quantity.toString()) }
        val boxes=s.boxes.filter { it.projectId==item.projectId && it.status!="ARCHIVED" }
        FormDialog(tr(R.string.box_loose),{ box=false },{ val target=id; val count=quantity.toInt(); vm.run { vm.repository.boxLoose(item.id,target,count) }; box=false },valid=boxes.any { it.id==id } && quantity.toIntOrNull() in 1..item.quantity) {
            Text(tr(R.string.box_loose_note)); Text(item.name); Choice(tr(R.string.boxes),id,listOf("" to tr(R.string.unassigned))+boxes.map { it.id to "${it.code} · ${it.name}" }) { id=it }
            Field(tr(R.string.quantity),quantity,{ quantity=it },true)
        }
    }
}

@Composable fun StoredInventoryDialog(place:StoragePlace,s:Snapshot,vm:AppViewModel,close:()->Unit) {
    var query by remember { mutableStateOf("") }
    val needle=com.moveventory.app.domain.SearchText.normalize(query)
    val loose=s.operations.loose.filter { item->item.projectId==place.projectId && s.planning.loosePlacements.any { it.looseId==item.id && it.storageId==place.id && it.retrievedAt==null } }
    fun matches(text:String)=needle.isBlank() || needle.split(' ').all { com.moveventory.app.domain.SearchText.normalize(text).contains(it) }
    val contents=s.items.groupBy { it.boxId }
    val boxes=s.boxes.filter { it.projectId==place.projectId && it.status=="STORAGE" && it.location==place.label }
    val foundBoxes=boxes.filter { matches(it.code+" "+it.name+" "+it.notes+" "+it.destination+" "+contents[it.id].orEmpty().joinToString { item->item.name+" "+item.category+" "+item.tags+" "+item.description }) }
    val foundLoose=loose.filter { item->val plan=s.planning.loosePlans.find { it.looseId==item.id }; matches(listOf(item.name,item.notes,plan?.category.orEmpty(),plan?.tags.orEmpty(),plan?.condition.orEmpty(),plan?.unit.orEmpty()).joinToString(" ")) }
    AlertDialog(onDismissRequest=close,title={ Text(place.label) },confirmButton={ TextButton(close) { Text(tr(R.string.back)) } },text={
        LazyColumn(verticalArrangement=Arrangement.spacedBy(12.dp)) {
            item { Text(tr(R.string.loose_storage_note)); Field(tr(R.string.finder_hint),query,{ query=it }) }
            items(foundBoxes,key={ "box-"+it.id }) { b->TextButton({ vm.openedBox.value=b.id; close() }) { Text("${b.code} · ${b.name}") } }
            items(foundLoose,key={ "loose-"+it.id }) { item->Column { Text(item.name,style=MaterialTheme.typography.titleMedium); LooseDetails(item,s,vm) } }
            if(foundBoxes.isEmpty() && foundLoose.isEmpty()) item { Text(tr(if(query.isBlank()) R.string.operations_empty else R.string.no_matches)) }
        }
    })
}

package com.moveventory.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.moveventory.app.data.*

@Composable fun UnpackingScreen(s:Snapshot,p:Project,vm:AppViewModel,back:()->Unit) {
    androidx.activity.compose.BackHandler(onBack=back)
    val summary=unpackingOverview(s,p.id); val number=java.text.NumberFormat.getIntegerInstance(appLocale())
    var unpack by remember { mutableStateOf<Box?>(null) }
    LazyColumn(contentPadding=PaddingValues(22.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        item { TextButton(back) { Text(tr(R.string.back)) }; PageTitle(tr(R.string.unpacking_dashboard),tr(R.string.recorded_insights)) }
        item { Panel {
            listOf(R.string.delivered_boxes to summary.delivered.toLong(),R.string.awaiting_unpacking to summary.awaiting.toLong(),R.string.partially_unpacked to summary.partial.toLong(),R.string.completed_rooms to summary.completedRooms.toLong(),R.string.remaining_items to summary.remaining).forEach { (label,value)->Text("${tr(label)}: ${number.format(value)}") }
            Text(tr(R.string.sequence_note))
        } }
        items(summary.ordered,key={ it.id }) { b->Panel {
            Text("${b.code} · ${b.name}",style=MaterialTheme.typography.titleLarge); Text(b.destination); Text(optionLabel(if(b.openFirst) "OPEN_FIRST" else s.planning.boxPlans.find { it.boxId==b.id }?.priority ?: "STANDARD"))
            TextButton({ vm.openedBox.value=b.id }) { Text(tr(R.string.contents)) }; OutlinedButton({ unpack=b }) { Text(tr(R.string.unpack_box)) }
        } }
        if(summary.ordered.isEmpty()) item { Text(tr(R.string.operations_empty)) }
    }
    unpack?.let { b->Confirm(tr(R.string.unpack_box),b.code+" · "+b.name,{ unpack=null }) { vm.run { vm.repository.markBoxUnpacked(b.id) }; unpack=null } }
}

@Composable fun LocalToolsScreen(s:Snapshot,p:Project,vm:AppViewModel,activity:MainActivity,back:()->Unit) {
    androidx.activity.compose.BackHandler(onBack=back)
    val number=java.text.NumberFormat.getIntegerInstance(appLocale()); val overview=unpackingOverview(s,p.id)
    val tasks=s.tasks.filter { it.projectId==p.id && !it.done }
    var supplies by remember { mutableStateOf(false) }; var enquiry by remember { mutableStateOf(false) }
    var commandText by remember { mutableStateOf("") }
    val commandHelp=tr(R.string.voice_command_help,tr(R.string.command_search),tr(R.string.command_add),tr(R.string.command_status))
    LazyColumn(contentPadding=PaddingValues(22.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        item { TextButton(back) { Text(tr(R.string.back)) }; PageTitle(tr(R.string.local_tools),tr(R.string.assistant_local_note)) }
        item { Panel {
            Text(commandHelp)
            Field(tr(R.string.review_command),commandText,{ commandText=it })
            OutlinedButton({ activity.transcript=commandText },enabled=commandText.isNotBlank() && commandText.length<=512) { Text(tr(R.string.review_command)) }
        } }
        item { Panel { Text(tr(R.string.summary),style=MaterialTheme.typography.titleLarge)
            Text("${tr(R.string.boxes)}: ${number.format(s.boxes.count { it.projectId==p.id && it.status!="ARCHIVED" })}")
            Text("${tr(R.string.remaining_items)}: ${number.format(overview.remaining)}")
            Text("${tr(R.string.not_delivered)}: ${number.format(s.boxes.count { it.projectId==p.id && it.status !in listOf("DELIVERED","UNPACKING","UNPACKED","ARCHIVED") })}")
            Text("${tr(R.string.tasks)}: ${number.format(tasks.size)}")
        } }
        item { Panel { Text(tr(R.string.tasks),style=MaterialTheme.typography.titleLarge)
            tasks.forEach { Text(it.title) }; if(tasks.isEmpty()) Text(tr(R.string.operations_empty))
            if(tasks.isNotEmpty()) TextButton({ activity.speak(tasks.joinToString(". ") { it.title }) }) { Text(tr(R.string.read_aloud)) }
        } }
        item { Panel { Text(tr(R.string.room_sequence),style=MaterialTheme.typography.titleLarge); Text(tr(R.string.sequence_note))
            suggestedRoomOrder(s,p.id).forEachIndexed { index,room->Text("${number.format(index+1)}. ${room.name}") }
        } }
        item { Panel { Text(tr(R.string.possible_duplicates),style=MaterialTheme.typography.titleLarge); Text(tr(R.string.duplicates_note)) } }
        items(possibleDuplicates(s,p.id)) { group->Panel { group.forEach { item->val box=s.boxes.first { it.id==item.boxId }
            TextButton({ vm.openedBox.value=box.id }) { Text("${item.name} · ${box.code} · ${number.format(item.quantity)}") }
        } } }
        item { Panel { OutlinedButton({ supplies=true }) { Text(tr(R.string.supply_checklist)) }; OutlinedButton({ enquiry=true }) { Text(tr(R.string.enquiry_draft)) } } }
    }
    if(supplies) {
        val initial=tr(R.string.supplies_template)
        var text by remember { mutableStateOf(initial) }; val lines=text.lines().map { it.trim() }.filter { it.isNotBlank() }
        FormDialog(tr(R.string.supply_checklist),{ supplies=false },{ val reviewed=lines.toList(); vm.run { vm.repository.addReviewedSupplyTasks(p.id,reviewed) }; supplies=false },tr(R.string.add_selected_tasks),valid=lines.size in 1..20 && lines.all { it.length<=160 }) {
            Text(tr(R.string.plan_note)); OutlinedTextField(text,{ text=it.take(4000) },Modifier.fillMaxWidth(),minLines=6,label={ Text(tr(R.string.tasks)) })
        }
    }
    if(enquiry) {
        val locale=appLocale(); val unknown=tr(R.string.unassigned)
        val date=runCatching { java.time.LocalDate.parse(p.movingDate).format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM).withLocale(locale)) }.getOrElse { unknown }
        val initial=tr(R.string.enquiry_template,date); var draft by remember { mutableStateOf(initial) }
        AlertDialog(onDismissRequest={ enquiry=false },title={ Text(tr(R.string.enquiry_draft)) },confirmButton={ TextButton({ enquiry=false }) { Text(tr(R.string.back)) } },text={
            OutlinedTextField(draft,{ draft=it.take(4000) },Modifier.fillMaxWidth(),minLines=8,maxLines=14,label={ Text(tr(R.string.enquiry_draft)) })
        })
    }
}

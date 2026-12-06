@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.moveventory.app
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.moveventory.app.data.*
import com.moveventory.app.domain.Money

@Composable fun PlanningCenter(s:Snapshot,p:Project,vm:AppViewModel,activity:MainActivity,back:()->Unit) {
    androidx.activity.compose.BackHandler(onBack=back)
    var query by remember { mutableStateOf("") }; var section by remember { mutableStateOf("project") }; var editing by remember { mutableStateOf<Any?>(null) }
    var expense by remember { mutableStateOf<Expense?>(null) }; var quote by remember { mutableStateOf<Quote?>(null) }
    var remove by remember { mutableStateOf<Any?>(null) }; var export by remember { mutableStateOf<Attachment?>(null) }; var rename by remember { mutableStateOf<Attachment?>(null) }
    val boxes=s.boxes.filter { it.projectId==p.id }; val items=s.items.filter { i->boxes.any { it.id==i.boxId } }
    val sections=listOf("project" to tr(R.string.project),"rooms" to tr(R.string.rooms),"boxes" to tr(R.string.boxes),"items" to tr(R.string.contents),"tasks" to tr(R.string.tasks),"expenses" to tr(R.string.budget_title),"quotes" to tr(R.string.quotes),"companies" to tr(R.string.contacts),"members" to tr(R.string.household),"attachments" to tr(R.string.attachments),"storage" to tr(R.string.storage_places))
    val records:List<Pair<String,Any>> = when(section) {
        "project"->listOf(p.name to (s.planning.projectPlans.find { it.projectId==p.id } ?: ProjectPlan(p.id)))
        "rooms"->s.rooms.filter { it.projectId==p.id }.map { it.name to (s.planning.roomPlans.find { plan->plan.roomId==it.id } ?: RoomPlan(it.id)) }
        "boxes"->boxes.map { "${it.code} · ${it.name}" to (s.planning.boxPlans.find { plan->plan.boxId==it.id } ?: BoxPlan(it.id)) }
        "items"->items.map { "${it.name} · ${boxes.find { b->b.id==it.boxId }?.code}" to (s.planning.itemPlans.find { plan->plan.itemId==it.id } ?: ItemPlan(it.id)) }
        "tasks"->s.tasks.filter { it.projectId==p.id }.map { it.title to (s.planning.taskPlans.find { plan->plan.taskId==it.id } ?: TaskPlan(it.id)) }
        "expenses"->s.expenses.filter { it.projectId==p.id }.map { it.title to (s.planning.expensePlans.find { plan->plan.expenseId==it.id } ?: ExpensePlan(it.id)) }
        "quotes"->s.quotes.filter { it.projectId==p.id }.map { it.company to (s.planning.quotePlans.find { plan->plan.quoteId==it.id } ?: QuotePlan(it.id)) }
        "companies"->s.operations.companies.filter { it.projectId==p.id }.map { it.name to (s.planning.companyPlans.find { plan->plan.companyId==it.id } ?: CompanyPlan(it.id)) }
        "members"->s.operations.members.filter { it.projectId==p.id }.map { it.name to (s.planning.memberPlans.find { plan->plan.memberId==it.id } ?: MemberPlan(it.id)) }
        "attachments"->s.operations.attachments.filter { it.projectId==p.id }.map { it.name to (s.planning.attachmentPlans.find { plan->plan.attachmentId==it.id } ?: AttachmentPlan(it.id)) }
        else->s.operations.storage.filter { it.projectId==p.id }.map { it.label to (s.planning.storagePlans.find { plan->plan.storageId==it.id } ?: StoragePlan(it.id)) }
    }
    LazyColumn(contentPadding=PaddingValues(22.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        item { TextButton(back) { Text(tr(R.string.back)) }; PageTitle(tr(R.string.planning_details),tr(R.string.planning_note)); Choice(tr(R.string.planning_details),section,sections) { section=it }; if(section=="attachments") Field(tr(R.string.document_search),query,{ query=it }) }
        if(records.isEmpty()) item { Text(tr(R.string.operations_empty)) }
        items(records.filter { (name,value)->section!="attachments" || com.moveventory.app.domain.SearchText.matches(query,name+" "+(value as AttachmentPlan).notes+" "+value.category) }) { (name,record)->Panel {
            Text(name,style=MaterialTheme.typography.titleLarge)
            TextButton({ editing=record }) { Text(tr(R.string.edit_details)) }
            if(record is RoomPlan) TextButton({ remove=s.rooms.first { it.id==record.roomId } }) { Text(tr(R.string.delete)) }
            if(record is ExpensePlan) { val e=s.expenses.first { it.id==record.expenseId }; Text(moneyFormat(e.amount,e.currency)); FlowRow { TextButton({ expense=e }) { Text(tr(R.string.edit)) }; TextButton({ remove=e }) { Text(tr(R.string.delete)) } } }
            if(record is QuotePlan) { val q=s.quotes.first { it.id==record.quoteId }; Text(moneyFormat(q.amount,q.currency)); Text(q.services)
                Text(tr(R.string.quote_comparison_note)); Text(tr(R.string.payment_history_note)); TextButton({ quote=q }) { Text(tr(R.string.edit)) }; TextButton({ remove=q },enabled=s.operations.payments.none { it.quoteId==q.id }) { Text(tr(R.string.delete)) }
                if(record.expiryDate.isNotBlank()) Text("${tr(R.string.plan_expiryDate)}: ${record.expiryDate}")
                if(record.deposit.isNotBlank()) Text("${tr(R.string.plan_deposit)}: ${moneyFormat(record.deposit,q.currency)}")
                Text(tr(R.string.missing_services,listOf(record.packing,record.loading,record.unloading,record.dismantling,record.reassembly,record.storage,record.materials).count { it=="UNKNOWN" }))
                val peers=s.quotes.filter { other->other.id!=q.id && other.projectId==p.id && other.currency==q.currency && other.services.trim().equals(q.services.trim(),true) && record.movingDate.isNotBlank() && s.planning.quotePlans.any { it.quoteId==other.id && it.movingDate==record.movingDate && quoteScope(it)==quoteScope(record) && quoteScope(it).none { v->v=="UNKNOWN" || v.isBlank() } } }
                if(peers.isNotEmpty()) Text("${tr(R.string.lowest_comparable)}: ${moneyFormat((peers+q).minOf { Money.parse(it.amount,it.currency) }.toPlainString(),q.currency)}")
                peers.forEach { other->Text("${tr(R.string.price_difference)} · ${other.company}: ${moneyFormat((Money.parse(other.amount,q.currency)-Money.parse(q.amount,q.currency)).toPlainString(),q.currency)}") }
            }
            if(record is AttachmentPlan) { val a=s.operations.attachments.first { it.id==record.attachmentId }; Text(a.mime); Text(tr(R.string.document_replace_note)); TextButton({ rename=a }) { Text(tr(R.string.rename_document)) }; TextButton({ activity.importAttachment(p.id,a.boxId,a.id) }) { Text(tr(R.string.replace_document)) }; TextButton({ export=a }) { Text(tr(R.string.export_document)) } }
        } }
    }
    export?.let { a->Confirm(tr(R.string.export_document),tr(R.string.document_export_note),{ export=null }) { activity.exportAttachment(a); export=null } }
    rename?.let { a->var name by remember(a.id) { mutableStateOf(a.name) }; FormDialog(tr(R.string.rename_document),{ rename=null },{ vm.run { vm.repository.renameAttachment(a.id,name) }; rename=null },valid=name.isNotBlank() && name.length<=160) { Field(tr(R.string.document_name),name,{ name=it }) } }
    editing?.let { PlanEditor(it,s,p,vm) { editing=null } }
    expense?.let { e->FinancialEditor(e,null,s,vm) { expense=null } }
    quote?.let { q->FinancialEditor(null,q,s,vm) { quote=null } }
    remove?.let { value->Confirm(tr(R.string.delete),tr(R.string.confirm_delete),{ remove=null }) { vm.run { when(value) { is RoomRecord->vm.repository.removeRoom(value); is Expense->vm.repository.removeExpense(value); is Quote->vm.repository.removeQuote(value) } }; remove=null } }
}
fun quoteScope(p:QuotePlan)=listOf(p.packing,p.loading,p.unloading,p.dismantling,p.reassembly,p.storage,p.materials,p.insurance,p.exclusions,p.cancellation,p.additionalCharges)

@Composable fun PlanEditor(record:Any,s:Snapshot,p:Project,vm:AppViewModel,close:()->Unit) {
    val gson=remember { com.google.gson.Gson() }
    val initial=remember(record) { gson.toJsonTree(record).asJsonObject }
    // Reflection order differs across Android runtimes. Explicit lists also keep
    // primary keys and any future internal-only fields out of the editor.
    val fields=remember(record) { when(record) {
        is ProjectPlan->listOf("packingStart","completionDate","stage","companyId","reminder","notes")
        is RoomPlan->listOf("propertyId","colour","icon","plannedBoxes","notes","checklist")
        is BoxPlan->listOf("size","length","width","height","lengthUnit","weight","weightUnit","packingDate","priority","memberId")
        is ItemPlan->listOf("unit")
        is TaskPlan->listOf("category","priority","roomId")
        is QuotePlan->listOf("companyId","quoteDate","expiryDate","movingDate","deposit","packing","loading","unloading","dismantling","reassembly","storage","materials","additionalCharges","insurance","exclusions","cancellation","reminder","notes")
        is ExpensePlan->listOf("category","date","notes")
        is CompanyPlan->listOf("address","services","booking")
        is MemberPlan->listOf("avatar","roomId","notes")
        is AttachmentPlan->listOf("category","condition","itemId","quoteId","expenseId","taskId","storageId","notes","expiryDate","reminder")
        is StoragePlan->listOf("reminder")
        else->error("Unsupported planning record")
    } }
    val values=remember(record) { mutableStateMapOf<String,String>().apply { initial.entrySet().forEach { put(it.key,it.value.asString) } } }
    fun candidate():Any { val json=com.google.gson.JsonObject(); values.forEach { (k,v)->json.addProperty(k,v) }; return gson.fromJson(json,record.javaClass) }
    val valid=runCatching { PlanningRules.validate(s.copy(planning=withPlan(s,candidate()))) }.isSuccess
    FormDialog(tr(R.string.edit_details),close,{ val value=candidate(); vm.run { vm.repository.savePlan(value) }; close() },valid=valid) {
        fields.forEach { key->
            val label=planLabel(key)
            val refs=when(key) {
                "propertyId"->s.operations.properties.filter { it.projectId==p.id }.map { it.id to it.label }
                "companyId"->s.operations.companies.filter { it.projectId==p.id }.map { it.id to it.name }
                "memberId"->s.operations.members.filter { it.projectId==p.id }.map { it.id to it.name }
                "roomId"->s.rooms.filter { it.projectId==p.id }.map { it.id to it.name }
                "itemId"->s.items.filter { i->s.boxes.any { it.id==i.boxId && it.projectId==p.id } }.map { it.id to it.name }
                "quoteId"->s.quotes.filter { it.projectId==p.id }.map { it.id to it.company }
                "expenseId"->s.expenses.filter { it.projectId==p.id }.map { it.id to it.title }
                "taskId"->s.tasks.filter { it.projectId==p.id }.map { it.id to it.title }
                "storageId"->s.operations.storage.filter { it.projectId==p.id }.map { it.id to it.label }
                else->null
            }
            val options=when(key) {
                "stage"->PlanningRules.stages; "priority"->PlanningRules.priorities
                "colour"->listOf("TEAL","SLATE","SAND","BLUE","PLUM"); "icon"->listOf("ROOM","KITCHEN","BEDROOM","BATHROOM","OFFICE","GARAGE","GARDEN")
                "lengthUnit"->listOf("cm","in"); "weightUnit"->listOf("kg","lb"); "booking"->listOf("UNDECIDED","CONTACTED","BOOKED","CANCELLED")
                "avatar"->listOf("PERSON","STAR","HOME","LEAF"); "reminder"->listOf("OFF","ON"); "condition"->listOf("GENERAL","BEFORE","AFTER")
                "category"->if(record is AttachmentPlan) listOf("QUOTE","INVOICE","STORAGE","RECEIPT","INSURANCE","CHECKLIST","HANDOVER","DELIVERY","PHOTO","OTHER") else PlanningRules.categories
                "packing","loading","unloading","dismantling","reassembly","storage","materials"->listOf("UNKNOWN","YES","NO")
                else->null
            }
            when {
                refs!=null->Choice(label,values[key].orEmpty(),listOf("" to tr(R.string.unassigned))+refs) { values[key]=it }
                options!=null->Choice(label,values[key].orEmpty(),options.map { it to optionLabel(it) }) { values[key]=it }
                key in listOf("notes","checklist","insurance","exclusions","cancellation","services","address")->OutlinedTextField(values[key].orEmpty(),{ values[key]=it.take(4000) },Modifier.fillMaxWidth(),label={ Text(label) },minLines=2,maxLines=6)
                else->Field(label,values[key].orEmpty(),{ values[key]=it },key in listOf("plannedBoxes","length","width","height","weight","deposit","additionalCharges"))
            }
        }
        if(record is AttachmentPlan || record is StoragePlan) Text(tr(R.string.planning_reminder_note))
        if(!valid) Text(tr(R.string.planning_validation),color=MaterialTheme.colorScheme.error)
    }
}

@Composable fun QuietHoursDialog(vm:AppViewModel,close:()->Unit) {
    val settings by vm.settings.collectAsState()
    var start by remember { mutableStateOf(settings.quietStart) }; var end by remember { mutableStateOf(settings.quietEnd) }
    FormDialog(tr(R.string.quiet_hours),close,{ vm.quietHours(start,end); close() },valid=runCatching { require(Regex("[0-9]{2}:[0-9]{2}").matches(start) && Regex("[0-9]{2}:[0-9]{2}").matches(end)); java.time.LocalTime.parse(start); java.time.LocalTime.parse(end) }.isSuccess) {
        Text(tr(R.string.quiet_note)); Field(tr(R.string.quiet_start),start,{ start=it }); Field(tr(R.string.quiet_end),end,{ end=it })
    }
}

@Composable private fun FinancialEditor(e:Expense?,q:Quote?,s:Snapshot,vm:AppViewModel,close:()->Unit) {
    var name by remember { mutableStateOf(e?.title ?: q!!.company) }; var amount by remember { mutableStateOf(e?.amount ?: q!!.amount) }
    var currency by remember { mutableStateOf(e?.currency ?: q!!.currency) }; var services by remember { mutableStateOf(q?.services ?: "") }; var estimated by remember { mutableStateOf(e?.estimated ?: false) }
    val valid=name.isNotBlank() && runCatching { Money.parse(amount,currency); java.util.Currency.getInstance(currency)
        if(q!=null) { val paid=quotePaid(q,s.operations.payments); require(Money.parse(amount,currency)>=paid && (currency==q.currency || s.operations.payments.none { it.quoteId==q.id })) } }.isSuccess
    FormDialog(tr(R.string.edit),close,{ vm.run { if(e!=null) vm.repository.saveExpense(e.copy(title=name,amount=Money.parse(amount,currency).toPlainString(),currency=currency,estimated=estimated)) else vm.repository.saveQuote(q!!.copy(company=name,amount=Money.parse(amount,currency).toPlainString(),currency=currency,services=services)) }; close() },valid=valid) {
        Field(tr(R.string.label_name),name,{ name=it }); Field(tr(R.string.amount),amount,{ amount=it },true); Field(tr(R.string.currency),currency,{ currency=it.uppercase(java.util.Locale.ROOT) })
        if(q!=null) Field(tr(R.string.services),services,{ services=it }) else Toggle(tr(R.string.estimate),estimated,{ estimated=it })
    }
}

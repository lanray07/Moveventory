@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.moveventory.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.moveventory.app.data.*
import com.moveventory.app.domain.Money
import com.moveventory.app.domain.packedStatuses
import java.text.NumberFormat
import java.time.LocalDate
import androidx.room.withTransaction

@Composable fun RoomsScreen(data: Snapshot, project: Project, vm: AppViewModel) {
    var add by remember { mutableStateOf(false) }; var name by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<RoomRecord?>(null) }; var planning by remember { mutableStateOf<RoomPlan?>(null) }; var deleting by remember { mutableStateOf<RoomRecord?>(null) }
    val rooms = data.rooms.filter { it.projectId == project.id }
    LazyColumn(contentPadding = PaddingValues(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { PageTitle(tr(R.string.rooms), tr(R.string.empty_rooms)); Button({ add = true }) { Icon(Icons.Outlined.Add, null); Text(tr(R.string.new_room)) } }
        items(rooms, key = { it.id }) { room ->
            val boxes = data.boxes.filter { it.projectId == project.id && it.status!="ARCHIVED" && (it.sourceRoom == room.name || it.destination == room.name) }
            val packed = boxes.count { it.status in packedStatuses }
            val plan=data.planning.roomPlans.find { it.roomId==room.id } ?: RoomPlan(room.id)
            Panel {
                Row(verticalAlignment=Alignment.CenterVertically) { Icon(when(plan.icon) { "KITCHEN"->Icons.Outlined.Kitchen; "BEDROOM"->Icons.Outlined.Bed; "BATHROOM"->Icons.Outlined.Bathtub; "OFFICE"->Icons.Outlined.Computer; "GARAGE"->Icons.Outlined.Garage; "GARDEN"->Icons.Outlined.Park; else->Icons.Outlined.MeetingRoom },optionLabel(plan.icon),tint=when(plan.colour) { "SLATE"->Slate; "SAND"->androidx.compose.ui.graphics.Color(0xFF947039); "BLUE"->androidx.compose.ui.graphics.Color(0xFF386C9C); "PLUM"->androidx.compose.ui.graphics.Color(0xFF885F85); else->Teal }); Spacer(Modifier.width(8.dp)); Text(room.name,style=MaterialTheme.typography.titleLarge) }
                FlowRow { TextButton({ planning=plan }) { Text(tr(R.string.edit_details)) }; TextButton({ deleting=room }) { Text(tr(R.string.delete)) } }
                if(plan.plannedBoxes.isNotBlank()) Text("${tr(R.string.planned_boxes)}: ${plan.plannedBoxes}")
                data.operations.properties.find { it.id==plan.propertyId }?.let { Text(it.label) }
                if(plan.notes.isNotBlank()) Text(plan.notes)
                plan.checklist.lines().filter { it.isNotBlank() }.forEachIndexed { index,line->Row { Checkbox(line.startsWith("[x] "),{ checked->val lines=plan.checklist.lines().filter { it.isNotBlank() }.toMutableList(); lines[index]=(if(checked) "[x] " else "")+line.removePrefix("[x] "); vm.run { vm.repository.savePlan(plan.copy(checklist=lines.joinToString("\n"))) } }); Text(line.removePrefix("[x] "),Modifier.weight(1f)) } }
                TextButton({ editing=room; name=room.name }) { Text(tr(R.string.rename_room)) }; Text(tr(R.string.room_counts,boxes.size,packed,boxes.count { it.status in listOf("DELIVERED","UNPACKING","UNPACKED") },boxes.count { it.status=="UNPACKED" }))
                if(boxes.isNotEmpty()) LinearProgressIndicator(progress = { packed.toFloat() / boxes.size }, Modifier.fillMaxWidth())
                boxes.take(4).forEach { box -> TextButton({ vm.openedBox.value = box.id }) { Text("${box.code} · ${box.name}") } }
            }
        }
    }
    planning?.let { PlanEditor(it,data,project,vm) { planning=null } }
    deleting?.let { room->Confirm(tr(R.string.delete),tr(R.string.room_delete_note),{ deleting=null }) { vm.run { vm.repository.removeRoom(room) }; deleting=null } }
    if(add || editing!=null) FormDialog(tr(if(editing==null) R.string.new_room else R.string.rename_room), { add = false; editing=null; name="" }, {
        val old=editing; val renamed=name.trim()
        vm.run { if(old==null) { require(data.rooms.none { it.projectId==project.id && it.name.equals(renamed,true) }); vm.repository.dao.room(RoomRecord(projectId = project.id, name = renamed)) } else vm.repository.renameRoom(old,renamed) }
        name = ""; add = false; editing=null
    }, valid = name.isNotBlank()) {
        Field(tr(R.string.room_name), name, { name = it })
        if(editing!=null) Text(tr(R.string.room_rename_note))
    }
}

@Composable fun TasksScreen(data: Snapshot, project: Project, vm: AppViewModel, activity:MainActivity) {
    val locale=appLocale()
    var add by remember { mutableStateOf(false) }; var edit by remember { mutableStateOf<MovingTask?>(null) }
    var delete by remember { mutableStateOf<MovingTask?>(null) }; var templates by remember { mutableStateOf(false) }
    val tasks = data.tasks.filter { it.projectId == project.id }
    LazyColumn(contentPadding = PaddingValues(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { PageTitle(tr(R.string.tasks), tr(R.string.task_progress, tasks.count { it.done }, tasks.size)); Button({ add = true }) { Text(tr(R.string.new_task)) }; OutlinedButton({ templates=true }) { Text(tr(R.string.checklist_templates)) } }
        if(tasks.isEmpty()) item { Text(tr(R.string.empty_tasks)) }
        items(tasks, key = { it.id }) { task -> Panel {
            val options=data.operations.taskOptions.find { it.taskId==task.id } ?: TaskOptions(task.id)
            val effectiveDate=ReminderPolicy.due(task,options,project)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(task.done, { vm.run { vm.repository.dao.task(task.copy(done = it)) } })
                Column(Modifier.weight(1f)) {
                    Text(task.title)
                    if(effectiveDate!=null) Text(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM).withLocale(locale).format(effectiveDate),style=MaterialTheme.typography.bodySmall)
                    data.operations.members.find { it.id==options.memberId }?.let { Text("${tr(R.string.task_owner)}: ${it.name}",style=MaterialTheme.typography.bodySmall) }
                }
                IconButton({ vm.run { vm.repository.duplicateTask(task.id) } }) { Icon(Icons.Outlined.ContentCopy,tr(R.string.task_duplicate)) }
                IconButton({ edit = task }) { Icon(Icons.Outlined.Edit, tr(R.string.edit)) }
                IconButton({ delete = task }) { Icon(Icons.Outlined.DeleteOutline, tr(R.string.delete)) }
            }
        } }
    }
    if(templates) ChecklistTemplates(project,vm) { templates=false }
    if(add || edit != null) {
        var title by remember(edit) { mutableStateOf(edit?.title ?: "") }; var due by remember(edit) { mutableStateOf(edit?.dueDate ?: "") }
        val options=data.operations.taskOptions.find { it.taskId==edit?.id }
        var owner by remember(edit) { mutableStateOf(options?.memberId ?: "") }; var notes by remember(edit) { mutableStateOf(options?.notes ?: "") }
        var reminder by remember(edit) { mutableStateOf(options?.reminder ?: false) }; var relative by remember(edit) { mutableStateOf(options?.relativeDays?.toString() ?: "") }
        FormDialog(tr(R.string.new_task), { add = false; edit = null }, {
            val task = (edit ?: MovingTask(projectId = project.id, title = title)).copy(title = title.trim(), dueDate = due)
            vm.run { vm.repository.database.withTransaction { vm.repository.dao.task(task); vm.repository.database.operations().taskOption((options ?: TaskOptions(task.id)).copy(memberId=owner.ifBlank { null },notes=notes,reminder=reminder,relativeDays=relative.toIntOrNull())) } }; add = false; edit = null
        }, valid = title.isNotBlank() && (due.isBlank() || runCatching { LocalDate.parse(due) }.isSuccess) && (relative.isBlank() || relative.toIntOrNull() in -3650..3650) && (!reminder || (relative.isNotBlank() && project.movingDate.isNotBlank()) || due.isNotBlank())) {
            Field(tr(R.string.task_title), title, { title = it }); Field(tr(R.string.due_date), due, { due = it })
            Choice(tr(R.string.task_owner),owner,listOf("" to tr(R.string.unassigned))+data.operations.members.filter { it.projectId==project.id }.map { it.id to it.name }) { owner=it }
            Field(tr(R.string.task_notes),notes,{ notes=it })
            Field(tr(R.string.relative_days),relative,{ relative=it },true)
            Toggle(tr(R.string.task_reminder),reminder,{ enabled->if(enabled) activity.enableReminder { reminder=true } else reminder=false }); Text(tr(R.string.reminder_note)); Text(tr(R.string.task_date_note))
        }
    }
    delete?.let { task -> Confirm(tr(R.string.delete), tr(R.string.confirm_delete), { delete = null }) { vm.run { vm.repository.removeTask(task) }; delete = null } }
}

@Composable fun MoreScreen(data: Snapshot, project: Project, vm: AppViewModel, activity: MainActivity) {
    val settings by vm.settings.collectAsState()
    var expense by remember { mutableStateOf(false) }; var quote by remember { mutableStateOf(false) }; var backup by remember { mutableStateOf<Boolean?>(null) }
    var deleteAll by remember { mutableStateOf(false) }; var editProject by remember { mutableStateOf(false) }; var plan by remember { mutableStateOf(false) }
    var insights by remember { mutableStateOf(false) }; var unpacking by remember { mutableStateOf(false) }; var localTools by remember { mutableStateOf(false) }
    if(unpacking) { UnpackingScreen(data,project,vm) { unpacking=false }; return }
    if(localTools) { LocalToolsScreen(data,project,vm,activity) { localTools=false }; return }
    if(insights) { InsightsScreen(data,project) { insights=false }; return }
    var quiet by remember { mutableStateOf(false) }
    var operations by remember { mutableStateOf(false) }; var details by remember { mutableStateOf(false) }; var duplicate by remember { mutableStateOf(false) }; var deleteProject by remember { mutableStateOf(false) }
    if(details) { PlanningCenter(data,project,vm,activity) { details=false }; return }
    if(operations) { OperationsScreen(data,project,vm,activity) { operations=false }; return }
    val expenses = data.expenses.filter { it.projectId == project.id }; val quotes = data.quotes.filter { it.projectId == project.id }
    LazyColumn(contentPadding = PaddingValues(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item { PageTitle(tr(R.string.more), tr(R.string.offline)); OutlinedButton({ insights=true }) { Text(tr(R.string.insights)) }; OutlinedButton({ unpacking=true }) { Text(tr(R.string.unpacking_dashboard)) } }
        item { Panel { Text(tr(R.string.operations),style=MaterialTheme.typography.titleLarge); Text(tr(R.string.operations_note)); Button({ operations=true }) { Text(tr(R.string.operations)) } } }
        item { Panel { Text(tr(R.string.project), style = MaterialTheme.typography.titleLarge)
            Text(project.name); TextButton({ details=true }) { Text(tr(R.string.planning_details)) }; FlowRow { TextButton({ editProject = true }) { Text(tr(R.string.edit_project)) }
                TextButton({ vm.run { vm.repository.dao.project(project.copy(archived = !project.archived)) } }) { Text(tr(R.string.archive_project)) }
                TextButton({ duplicate=true }) { Text(tr(R.string.duplicate_project)) }; TextButton({ deleteProject=true }) { Text(tr(R.string.delete_project)) } }
        } }
        item { Panel {
            Text(tr(R.string.budget_title), style = MaterialTheme.typography.titleLarge)
            Text("${tr(R.string.budget)}: ${moneyFormat(project.budget, project.currency)}")
            val actual = expenses.filter { !it.estimated }
            val payments=data.operations.payments.filter { p->quotes.any { it.id==p.quoteId } }
            val totals=Money.totals(actual.map { it.currency to it.amount }).toMutableMap()
            payments.forEach { p->totals[p.currency]=(totals[p.currency] ?: java.math.BigDecimal.ZERO)+(if(p.refund) Money.parse(p.amount,p.currency).negate() else Money.parse(p.amount,p.currency)) }
            totals.forEach { (currency,total) -> Text("${tr(R.string.actual)}: ${moneyFormat(total.toPlainString(), currency)}") }
            Money.totals(expenses.filter { it.estimated }.map { it.currency to it.amount }).forEach { (currency,total) -> Text("${tr(R.string.estimate)}: ${moneyFormat(total.toPlainString(), currency)}") }
            Text("${tr(R.string.remaining)}: ${moneyFormat((Money.parse(project.budget,project.currency)-(totals[project.currency] ?: java.math.BigDecimal.ZERO)).toPlainString(), project.currency)}")
            if(expenses.isEmpty()) Text(tr(R.string.no_expenses))
            expenses.forEach { e -> Text("${e.title} · ${moneyFormat(e.amount, e.currency)} · ${tr(if(e.estimated) R.string.estimate else R.string.actual)}") }
            OutlinedButton({ expense = true }) { Text(tr(R.string.new_expense)) }
        } }
        item { Panel { Text(tr(R.string.quotes), style = MaterialTheme.typography.titleLarge); Text(tr(R.string.quote_note), style = MaterialTheme.typography.bodySmall)
            if(quotes.isEmpty()) Text(tr(R.string.no_quotes))
            quotes.sortedWith(compareBy<Quote> { it.currency }.thenBy { java.math.BigDecimal(it.amount) }).forEach { q ->
                Text("${q.company} · ${moneyFormat(q.amount, q.currency)}", style = MaterialTheme.typography.titleMedium); Text(q.services)
            }; OutlinedButton({ quote = true }) { Text(tr(R.string.new_quote)) }
        } }
        item { Panel { Text(tr(R.string.local_assistant), style = MaterialTheme.typography.titleLarge); Text(tr(R.string.plan_note)); Button({ plan = true }) { Text(tr(R.string.local_assistant)) }; OutlinedButton({ localTools=true }) { Text(tr(R.string.local_tools)) } } }
        item { Panel { Text(tr(R.string.settings), style = MaterialTheme.typography.titleLarge)
            Choice(tr(R.string.language), settings.locale, listOf("" to tr(R.string.system_language))+supportedLocales.map { tag->tag to java.util.Locale.forLanguageTag(tag).getDisplayName(java.util.Locale.forLanguageTag(tag)) }) { vm.setting("locale", it) }
            Toggle(tr(R.string.dark_mode), settings.dark, { vm.setting("dark", it) }); Toggle(tr(R.string.speak_enabled), settings.spoken, { vm.setting("spoken", it) })
            OutlinedButton({ quiet=true }) { Text(tr(R.string.quiet_hours)) }; TextButton({ activity.enableReminder {} }) { Text(tr(R.string.enable_notifications)) }
            Text(tr(R.string.app_lock_note)); if(activity.lockAvailable()) Toggle(tr(R.string.app_lock),settings.appLock,{ enabled->activity.setAppLock(enabled) })
            TextButton({ vm.clearSearches() }) { Text(tr(R.string.clear_searches)) }
        } }
        item { Panel { Text(tr(R.string.backup), style = MaterialTheme.typography.titleLarge); Text(tr(R.string.backup_note), style = MaterialTheme.typography.bodySmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) { OutlinedButton({ backup = false }) { Text(tr(R.string.backup)) }; OutlinedButton({ backup = true }) { Text(tr(R.string.restore)) } }
        } }
        item { Panel { Text(tr(R.string.premium), style = MaterialTheme.typography.titleLarge); Text(tr(R.string.premium_note)) } }
        item { Panel { Text(tr(R.string.privacy), style = MaterialTheme.typography.titleLarge); Text(tr(R.string.privacy_body)); TextButton({ deleteAll = true }) { Text(tr(R.string.delete_all), color = MaterialTheme.colorScheme.error) }; Text(tr(R.string.legal_note), style = MaterialTheme.typography.bodySmall) } }
    }
    if(quiet) QuietHoursDialog(vm) { quiet=false }
    if(duplicate) {
        var name by remember { mutableStateOf(project.name) }
        FormDialog(tr(R.string.duplicate_project),{ duplicate=false },{ vm.run { val p=vm.repository.duplicateProject(project.id,name); vm.selectedProject.value=p.id }; duplicate=false },valid=name.isNotBlank()) { Text(tr(R.string.duplicate_note)); Field(tr(R.string.duplicate_name),name,{ name=it }) }
    }
    if(deleteProject) Confirm(tr(R.string.delete_project),tr(R.string.delete_project_note),{ deleteProject=false }) { vm.run { vm.repository.deleteProject(project.id); vm.selectedProject.value=""; vm.openedBox.value=null }; deleteProject=false }
    if(editProject) ProjectForm(project, { editProject = false }) { name, date, planned, currency, budget -> vm.run { vm.repository.saveProject(project.copy(name = name, movingDate = date, plannedBoxes = planned.toIntOrNull(), currency = currency, budget = budget)) }; editProject = false }
    if(expense || quote) {
        var title by remember { mutableStateOf("") }; var amount by remember { mutableStateOf("") }; var currency by remember { mutableStateOf(project.currency) }
        var services by remember { mutableStateOf("") }; var estimated by remember { mutableStateOf(false) }
        FormDialog(tr(if(quote) R.string.new_quote else R.string.new_expense), { expense = false; quote = false }, {
            val isQuote = quote; vm.run { if(isQuote) vm.repository.dao.quote(Quote(projectId = project.id, company = title, amount = Money.parse(amount,currency).toPlainString(), currency = currency, services = services))
                else vm.repository.dao.expense(Expense(projectId = project.id, title = title, amount = Money.parse(amount,currency).toPlainString(), currency = currency, estimated = estimated)) }
            expense = false; quote = false
        }, valid = title.isNotBlank() && runCatching { Money.parse(amount,currency); java.util.Currency.getInstance(currency) }.isSuccess) {
            Field(tr(if(quote) R.string.company else R.string.expense_title), title, { title = it }); Field(tr(R.string.amount), amount, { amount = it }, true)
            Field(tr(R.string.currency), currency, { currency = it.uppercase(java.util.Locale.ROOT) })
            if(quote) Field(tr(R.string.services), services, { services = it }) else Toggle(tr(R.string.estimate), estimated, { estimated = it })
        }
    }
    backup?.let { restore ->
        var pass by remember { mutableStateOf("") }
        FormDialog(tr(if(restore) R.string.restore else R.string.backup), { backup = null }, { activity.backup(pass, restore); pass = ""; backup = null }, valid = pass.length >= 12) {
            Text(tr(R.string.backup_note)); Text(tr(R.string.backup_limit)); Field(tr(R.string.password), pass, { pass = it }, password = true)
        }
    }
    if(deleteAll) Confirm(tr(R.string.delete_all), tr(R.string.confirm_delete), { deleteAll = false }) {
        vm.eraseData(); deleteAll = false
    }
    if(plan) {
        val suggestions = data.rooms.filter { it.projectId == project.id }.map { tr(R.string.plan_task, it.name) }
        FormDialog(tr(R.string.local_assistant), { plan = false }, { vm.run {
            val existing = data.tasks.filter { it.projectId == project.id }.map { it.title }.toSet()
            suggestions.filter { it !in existing }.forEach { vm.repository.dao.task(MovingTask(projectId = project.id, title = it)) }
        }; plan = false }, tr(R.string.add_plan), valid = suggestions.isNotEmpty()) { Text(tr(R.string.plan_note)); suggestions.forEach { Text(it) } }
    }
}

@Composable fun moneyFormat(amount: String, currency: String): String {
    val locale = appLocale()
    return runCatching { Money.format(amount,currency,locale) }.getOrDefault("$currency $amount")
}

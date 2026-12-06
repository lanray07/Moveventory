package com.moveventory.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp
import com.moveventory.app.data.*
import com.moveventory.app.domain.*
import java.math.BigDecimal
import java.time.LocalDate
import java.time.temporal.ChronoUnit

fun storageProjection(storage:StoragePlace):BigDecimal?=runCatching {
    val start=LocalDate.parse(storage.startDate); val end=LocalDate.parse(storage.endDate); require(!end.isBefore(start))
    val whole=ChronoUnit.MONTHS.between(start,end); val months=maxOf(1,whole+if(start.plusMonths(whole)<end) 1 else 0)
    Money.parse(storage.monthlyCost,storage.currency)*BigDecimal.valueOf(months)
}.getOrNull()

@Composable fun InsightsScreen(s:Snapshot,p:Project,back:()->Unit) {
    androidx.activity.compose.BackHandler(onBack=back)
    val boxes=s.boxes.filter { it.projectId==p.id && it.status!="ARCHIVED" }; val items=s.items.filter { item->boxes.any { it.id==item.boxId } }
    val format=java.text.NumberFormat.getIntegerInstance(appLocale())
    LazyColumn(contentPadding=PaddingValues(22.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        item { TextButton(back) { Text(tr(R.string.back)) }; PageTitle(tr(R.string.insights),tr(R.string.recorded_insights)) }
        item { Panel { Text(tr(R.string.boxes),style=MaterialTheme.typography.titleLarge); Text(format.format(boxes.size))
            boxes.groupingBy { it.status }.eachCount().forEach { (status,count)->Text("${statusText(status)}: ${format.format(count)}") }
            Text("${tr(R.string.fragile)}: ${format.format(boxes.count { it.fragile })}"); Text("${tr(R.string.open_first)}: ${format.format(boxes.count { it.openFirst || s.planning.boxPlans.any { plan->plan.boxId==it.id && plan.priority in listOf("OPEN_FIRST","ESSENTIAL","SAME_DAY") } })}")
            Text("${tr(R.string.remaining_items)}: ${format.format(items.sumOf { item->item.quantity.toLong()-(s.operations.itemOptions.find { it.itemId==item.id }?.unpacked ?: 0) })}")
            val rooms=s.rooms.filter { it.projectId==p.id }
            Text("${tr(R.string.completed_rooms)}: ${format.format(rooms.count { room->boxes.any { it.destination==room.name } && boxes.filter { it.destination==room.name }.all { it.status=="UNPACKED" } })}")
            rooms.forEach { room->Text("${room.name}: ${format.format(boxes.count { it.destination==room.name })}") }
        } }
        item { Panel { Text(tr(R.string.tasks),style=MaterialTheme.typography.titleLarge); Text(tr(R.string.task_progress,s.tasks.count { it.projectId==p.id && it.done },s.tasks.count { it.projectId==p.id })) } }
        item { Panel { Text(tr(R.string.budget_title),style=MaterialTheme.typography.titleLarge)
            s.expenses.filter { it.projectId==p.id }.groupBy { expense->(s.planning.expensePlans.find { it.expenseId==expense.id }?.category ?: "OTHER") to expense.estimated }.forEach { (group,values)->
                Text("${optionLabel(group.first)} · ${tr(if(group.second) R.string.estimate else R.string.actual)}")
                Money.totals(values.map { it.currency to it.amount }).forEach { (currency,total)->Text(moneyFormat(total.toPlainString(),currency)) }
            }
            val quotes=s.quotes.filter { it.projectId==p.id }; val actual=Money.totals(s.expenses.filter { it.projectId==p.id && !it.estimated }.map { it.currency to it.amount }).toMutableMap()
            quotes.forEach { q->actual[q.currency]=(actual[q.currency] ?: BigDecimal.ZERO)+quotePaid(q,s.operations.payments) }
            actual.forEach { (currency,total)->Text("${tr(R.string.actual)}: ${moneyFormat(total.toPlainString(),currency)}") }
            Text("${tr(R.string.remaining)}: ${moneyFormat((Money.parse(p.budget,p.currency)-(actual[p.currency] ?: BigDecimal.ZERO)).toPlainString(),p.currency)}")
        } }
        item { Panel { Text(tr(R.string.storage_projection),style=MaterialTheme.typography.titleLarge); Text(tr(R.string.storage_projection_note))
            s.operations.storage.filter { it.projectId==p.id && !it.archived }.forEach { storage->Text(storage.label); storageProjection(storage)?.let { Text(moneyFormat(it.toPlainString(),storage.currency)) } ?: Text(tr(R.string.recorded_location_unknown)) }
        } }
    }
}

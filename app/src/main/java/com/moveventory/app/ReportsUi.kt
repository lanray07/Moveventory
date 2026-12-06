package com.moveventory.app

import androidx.compose.material3.Text
import androidx.compose.runtime.*
import com.moveventory.app.data.*
import com.moveventory.app.domain.BoxStatus
import com.moveventory.app.reports.*

@Composable fun ReportsDialog(data:Snapshot,project:Project,activity:MainActivity,close:()->Unit) {
    var kind by remember { mutableStateOf(ReportKind.INVENTORY) }; var format by remember { mutableStateOf("PDF") }
    var privacy by remember { mutableStateOf(ReportPrivacy()) }; var confirm by remember { mutableStateOf(false) }
    val titles=mapOf(ReportKind.INVENTORY to tr(R.string.report_inventory),ReportKind.CONTENTS to tr(R.string.report_contents),ReportKind.ROOMS to tr(R.string.report_rooms),ReportKind.FRAGILE to tr(R.string.report_fragile),
        ReportKind.FIRST to tr(R.string.report_first),ReportKind.LOADING to tr(R.string.report_loading),ReportKind.DELIVERY to tr(R.string.report_delivery),ReportKind.STORAGE to tr(R.string.report_storage),
        ReportKind.TASKS to tr(R.string.tasks),ReportKind.BUDGET to tr(R.string.budget_title),ReportKind.QUOTES to tr(R.string.quotes),ReportKind.UNPACKING to tr(R.string.report_unpacking),ReportKind.SUMMARY to tr(R.string.report_summary))
    val copy=ReportCopy(titles.getValue(kind),tr(R.string.report_data),mapOf(
        "notes" to tr(R.string.notes),"condition" to tr(R.string.item_condition),"value" to tr(R.string.item_value),"delivered" to tr(R.string.delivered_boxes),"awaiting" to tr(R.string.not_delivered),"notLoaded" to tr(R.string.not_loaded),
        "done" to tr(R.string.done),"pending" to tr(R.string.report_pending),"member" to tr(R.string.household),"budget" to tr(R.string.budget),"estimate" to tr(R.string.estimate),"actual" to tr(R.string.actual),"refund" to tr(R.string.refund),
        "payment" to tr(R.string.payment),"remaining" to tr(R.string.remaining),"boxes" to tr(R.string.boxes),"items" to tr(R.string.contents),"tasks" to tr(R.string.tasks)),BoxStatus.entries.associate { it.name to statusText(it.name) },appLocale())
    FormDialog(tr(R.string.report_export),close,{ confirm=true },button=tr(R.string.export)) {
        Choice(tr(R.string.report_type),kind.name,ReportKind.entries.map { it.name to titles.getValue(it) }) { kind=ReportKind.valueOf(it) }
        Choice(tr(R.string.report_format),format,listOf("PDF" to "PDF","CSV" to "CSV","TEXT" to tr(R.string.report_text))) { format=it }
        Text(tr(R.string.report_privacy)); Toggle(tr(R.string.notes),privacy.notes,{ privacy=privacy.copy(notes=it) }); Toggle(tr(R.string.item_value),privacy.values,{ privacy=privacy.copy(values=it) })
        Toggle(tr(R.string.address),privacy.addresses,{ privacy=privacy.copy(addresses=it) }); Toggle(tr(R.string.household),privacy.members,{ privacy=privacy.copy(members=it) }); Toggle(tr(R.string.contacts),privacy.contacts,{ privacy=privacy.copy(contacts=it) })
    }
    if(confirm) Confirm(tr(R.string.report_export),tr(R.string.report_warning),{ confirm=false }) {
        activity.exportReport(data,project,kind,privacy,copy,format); confirm=false; close()
    }
}

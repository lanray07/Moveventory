package com.moveventory.app.reports

import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.text.*
import com.moveventory.app.data.*
import com.moveventory.app.domain.Money
import java.io.OutputStream
import java.text.NumberFormat
import java.util.Locale

enum class ReportKind { INVENTORY,CONTENTS,ROOMS,FRAGILE,FIRST,LOADING,DELIVERY,STORAGE,TASKS,BUDGET,QUOTES,UNPACKING,SUMMARY }
data class ReportPrivacy(val notes:Boolean=false,val values:Boolean=false,val addresses:Boolean=false,val members:Boolean=false,val contacts:Boolean=false)
data class ReportCopy(val title:String,val recorded:String,val labels:Map<String,String>,val statuses:Map<String,String>,val locale:Locale) {
    fun label(key:String)=requireNotNull(labels[key])
    fun status(value:String)=statuses[value] ?: value
    fun number(value:Number)=NumberFormat.getIntegerInstance(locale).format(value)
    fun money(value:String,currency:String)=Money.format(value,currency,locale)
}
data class MovingReport(val title:String,val project:String,val generated:String,val disclosure:String,val rows:List<Pair<String,String>>)

object MovingReports {
    fun create(s:Snapshot,project:Project,kind:ReportKind,privacy:ReportPrivacy,copy:ReportCopy):MovingReport {
        val boxes=s.boxes.filter { it.projectId==project.id }; val ids=boxes.map { it.id }.toSet()
        val items=s.items.filter { it.boxId in ids }.groupBy { it.boxId }; val options=s.operations.itemOptions.associateBy { it.itemId }
        val rows=mutableListOf<Pair<String,String>>()
        fun row(key:String,value:String) { rows+=key to value }
        fun box(b:Box,contents:Boolean=false) {
            row("${b.code} · ${b.name}",listOf(b.destination,copy.status(b.status),b.location).filter { it.isNotBlank() }.joinToString(" · "))
            if(privacy.notes && b.notes.isNotBlank()) row(copy.label("notes"),b.notes)
            if(contents) items[b.id].orEmpty().forEach { item->
                row(item.name,copy.number(item.quantity)+" × · "+listOf(item.category,item.tags).filter { it.isNotBlank() }.joinToString(" · "))
                if(privacy.notes && item.description.isNotBlank()) row(copy.label("notes"),item.description)
                options[item.id]?.let { o->
                    if(privacy.notes && o.condition.isNotBlank()) row(copy.label("condition"),o.condition)
                    if(privacy.values && o.value.isNotBlank()) row(copy.label("value"),copy.money(o.value,o.currency))
                }
            }
        }
        when(kind) {
            ReportKind.INVENTORY,ReportKind.CONTENTS->boxes.sortedBy { it.code }.forEach { box(it,true) }
            ReportKind.ROOMS->boxes.sortedWith(compareBy<Box> { it.destination }.thenBy { it.code }).forEach { box(it) }
            ReportKind.FRAGILE->boxes.filter { b->b.fragile || items[b.id].orEmpty().any { options[it.id]?.fragile==true } }.forEach { box(it,true) }
            ReportKind.FIRST->boxes.filter { b->b.openFirst || s.planning.boxPlans.any { it.boxId==b.id && it.priority in listOf("OPEN_FIRST","ESSENTIAL","SAME_DAY") } || items[b.id].orEmpty().any { options[it.id]?.priority==true } }.forEach { box(it,true) }
            ReportKind.LOADING,ReportKind.DELIVERY->s.operations.shipments.filter { it.projectId==project.id }.forEach { trip->
                row(trip.label,trip.destination)
                s.operations.shipmentBoxes.filter { it.shipmentId==trip.id }.forEach { assignment->
                    boxes.find { it.id==assignment.boxId }?.let { b->row("${b.code} · ${b.name}",copy.label(if(assignment.deliveredAt!=null) "delivered" else if(assignment.loadedAt!=null) "awaiting" else "notLoaded")) }
                }
            }
            ReportKind.STORAGE->{
                boxes.filter { it.status=="STORAGE" }.sortedBy { it.location }.forEach { box(it,true) }
                s.operations.loose.filter { it.projectId==project.id }.forEach { loose->s.planning.loosePlacements.find { it.looseId==loose.id && it.retrievedAt==null }?.let { placement->
                    val place=s.operations.storage.first { it.id==placement.storageId }; row(loose.name,copy.number(loose.quantity)+" × · "+place.label+" · "+loose.destination)
                    if(privacy.notes && loose.notes.isNotBlank()) row(copy.label("notes"),loose.notes)
                    s.planning.loosePlans.find { it.looseId==loose.id }?.let { plan->if(privacy.notes && plan.condition.isNotBlank()) row(copy.label("condition"),plan.condition); if(privacy.values && plan.value.isNotBlank()) row(copy.label("value"),copy.money(plan.value,plan.currency)) }
                } }
            }
            ReportKind.TASKS->s.tasks.filter { it.projectId==project.id }.forEach { t->
                val option=s.operations.taskOptions.find { it.taskId==t.id }
                val due=com.moveventory.app.ReminderPolicy.due(t,option ?: TaskOptions(t.id),project)?.format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM).withLocale(copy.locale)).orEmpty()
                row(t.title,listOf(copy.label(if(t.done) "done" else "pending"),due).filter { it.isNotBlank() }.joinToString(" · "))
                if(privacy.notes && !option?.notes.isNullOrBlank()) row(copy.label("notes"),option!!.notes)
                if(privacy.members) s.operations.members.find { it.id==option?.memberId }?.let { row(copy.label("member"),it.name) }
            }
            ReportKind.BUDGET->{
                row(copy.label("budget"),copy.money(project.budget,project.currency))
                s.expenses.filter { it.projectId==project.id }.forEach { row(it.title,copy.money(it.amount,it.currency)+" · "+copy.label(if(it.estimated) "estimate" else "actual")) }
                val quotes=s.quotes.filter { it.projectId==project.id }
                s.operations.payments.filter { p->quotes.any { it.id==p.quoteId } }.forEach { p->row(quotes.single { it.id==p.quoteId }.company,copy.money(p.amount,p.currency)+" · "+copy.label(if(p.refund) "refund" else "payment")) }
                val actual=Money.totals(s.expenses.filter { it.projectId==project.id && !it.estimated }.map { it.currency to it.amount }).toMutableMap()
                quotes.forEach { q->actual[q.currency]=(actual[q.currency] ?: java.math.BigDecimal.ZERO)+quotePaid(q,s.operations.payments) }
                actual.forEach { (currency,value)->row(copy.label("actual"),copy.money(value.toPlainString(),currency)) }
                row(copy.label("remaining"),copy.money((Money.parse(project.budget,project.currency)-(actual[project.currency] ?: java.math.BigDecimal.ZERO)).toPlainString(),project.currency))
            }
            ReportKind.QUOTES->s.quotes.filter { it.projectId==project.id }.sortedWith(compareBy<Quote> { it.currency }.thenBy { java.math.BigDecimal(it.amount) }).forEach { q->
                row(q.company,copy.money(q.amount,q.currency)+" · "+q.services)
                val paid=quotePaid(q,s.operations.payments)
                row(copy.label("payment"),copy.money(paid.toPlainString(),q.currency))
                row(copy.label("remaining"),copy.money((Money.parse(q.amount,q.currency)-paid).toPlainString(),q.currency))
            }
            ReportKind.UNPACKING->boxes.sortedBy { it.code }.forEach { b->box(b); items[b.id].orEmpty().forEach { row(it.name,copy.number(options[it.id]?.unpacked ?: 0)+" / "+copy.number(it.quantity)) } }
            ReportKind.SUMMARY->{
                row(copy.label("boxes"),copy.number(boxes.size))
                row(copy.label("items"),copy.number(items.values.flatten().sumOf { it.quantity.toLong() }+s.operations.loose.filter { it.projectId==project.id }.sumOf { it.quantity.toLong() }))
                boxes.groupingBy { it.status }.eachCount().forEach { (status,count)->row(copy.status(status),copy.number(count)) }
                row(copy.label("tasks"),copy.number(s.tasks.count { it.projectId==project.id && it.done })+" / "+copy.number(s.tasks.count { it.projectId==project.id }))
            }
        }
        if(kind==ReportKind.INVENTORY) s.operations.loose.filter { it.projectId==project.id }.forEach { row(it.name,copy.number(it.quantity)+" × · "+it.destination); if(privacy.notes && it.notes.isNotBlank()) row(copy.label("notes"),it.notes) }
        if(privacy.addresses) s.operations.properties.filter { it.projectId==project.id }.forEach { row(it.label,it.address) }
        if(privacy.members && kind!=ReportKind.TASKS) s.operations.members.filter { it.projectId==project.id }.forEach { row(copy.label("member"),it.name) }
        if(privacy.contacts) s.operations.companies.filter { it.projectId==project.id }.forEach { row(it.name,listOf(it.contact,it.phone,it.email,it.website).filter { it.isNotBlank() }.joinToString(" · ")) }
        return MovingReport(copy.title,project.name,java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM,java.text.DateFormat.SHORT,copy.locale).format(java.util.Date()),copy.recorded,rows)
    }
    fun text(report:MovingReport)=listOf("Moveventory · ${report.title}",report.project,report.generated,report.disclosure,"").plus(report.rows.map { "${it.first}: ${it.second}" }).joinToString("\n")
    fun csv(report:MovingReport,out:OutputStream) { out.bufferedWriter(Charsets.UTF_8).use { w->
        w.write("\uFEFF"); listOf("Moveventory" to report.title,report.project to report.generated,"" to report.disclosure).plus(report.rows).forEach { (a,b)->w.write(InventoryCsv.cell(a)+","+InventoryCsv.cell(b)+"\r\n") }
    } }
    fun pdf(report:MovingReport,out:OutputStream) {
        val document=PdfDocument(); val paint=TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color=Color.rgb(23,56,74); textSize=11f }
        var page:PdfDocument.Page?=null; var y=0f; var number=0
        fun nextPage() {
            val oldSize=paint.textSize; val oldTypeface=paint.typeface
            page?.let { document.finishPage(it) }; number++
            page=document.startPage(PdfDocument.PageInfo.Builder(595,842,number).create()); y=42f
            val canvas=page!!.canvas; paint.textSize=11f; paint.typeface=Typeface.create(Typeface.DEFAULT,Typeface.BOLD)
            canvas.drawText("MOVEVENTORY",36f,y,paint); canvas.drawText(number.toString(),548f,810f,paint)
            y+=22f; paint.textSize=17f
            paint.textSize=oldSize; paint.typeface=oldTypeface
        }
        fun paragraph(text:String,bold:Boolean=false,size:Float=11f) {
            paint.typeface=Typeface.create(Typeface.DEFAULT,if(bold) Typeface.BOLD else Typeface.NORMAL); paint.textSize=size
            val layout=StaticLayout.Builder.obtain(text,0,text.length,paint,523).setIncludePad(false).setLineSpacing(3f,1f).setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_LTR).build()
            var line=0
            while(line<layout.lineCount) {
                if(y+layout.getLineBottom(line)-layout.getLineTop(line)>784f) nextPage()
                var end=line+1
                while(end<layout.lineCount && y+layout.getLineBottom(end)-layout.getLineTop(line)<=784f) end++
                val height=layout.getLineBottom(end-1)-layout.getLineTop(line)
                page!!.canvas.apply { save(); clipRect(36f,y,559f,y+height); translate(36f,y-layout.getLineTop(line)); layout.draw(this); restore() }
                y+=height+7f; line=end
            }
        }
        try {
            nextPage(); paragraph(report.title,true,17f); paragraph(report.project,true,12f); paragraph(report.generated); paragraph(report.disclosure)
            report.rows.forEach { (label,value)->
                fun height(text:String,bold:Boolean):Int {
                    val measurement=TextPaint(paint).apply { textSize=11f; typeface=Typeface.create(Typeface.DEFAULT,if(bold) Typeface.BOLD else Typeface.NORMAL) }
                    return StaticLayout.Builder.obtain(text,0,text.length,measurement,523).setIncludePad(false).setLineSpacing(3f,1f).build().height
                }
                val required=height(label,true)+7+(if(value.isBlank()) 0 else height(value,false)+7)+4
                if(required<720 && y+required>784) nextPage()
                paragraph(label,true); if(value.isNotBlank()) paragraph(value); y+=4f
            }
            page?.let { document.finishPage(it); page=null }; document.writeTo(out)
        } finally { page?.let { document.finishPage(it) }; document.close() }
    }
}

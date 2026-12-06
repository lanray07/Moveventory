package com.moveventory.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.room.withTransaction
import com.moveventory.app.data.*

data class ChecklistSuggestion(val title:String,val daysBefore:Int,val category:String)

@Composable fun ChecklistTemplates(p:Project,vm:AppViewModel,close:()->Unit) {
    val suggestions=listOf(
        ChecklistSuggestion(tr(R.string.template_declutter),56,"DECLUTTER"),ChecklistSuggestion(tr(R.string.template_quotes),28,"REMOVALS"),
        ChecklistSuggestion(tr(R.string.template_supplies),28,"SUPPLIES"),ChecklistSuggestion(tr(R.string.template_address),14,"ADDRESS"),
        ChecklistSuggestion(tr(R.string.template_utilities),14,"UTILITIES"),ChecklistSuggestion(tr(R.string.template_broadband),14,"BROADBAND"),
        ChecklistSuggestion(tr(R.string.template_insurance),7,"INSURANCE"),ChecklistSuggestion(tr(R.string.template_pack),7,"PACKING"),
        ChecklistSuggestion(tr(R.string.template_clean),1,"CLEANING"),ChecklistSuggestion(tr(R.string.template_keys),1,"KEYS"),
        ChecklistSuggestion(tr(R.string.template_handover),0,"HANDOVER"),ChecklistSuggestion(tr(R.string.template_load),0,"LOADING"),
        ChecklistSuggestion(tr(R.string.template_delivery),0,"DELIVERY"),ChecklistSuggestion(tr(R.string.template_unpack),-1,"UNPACKING"),
        ChecklistSuggestion(tr(R.string.template_storage),-7,"STORAGE"),ChecklistSuggestion(tr(R.string.template_finish),-7,"OTHER"))
    val selected=remember { mutableStateMapOf<Int,Boolean>().apply { suggestions.indices.forEach { put(it,true) } } }
    FormDialog(tr(R.string.checklist_templates),close,{
        val picked=suggestions.filterIndexed { i,_->selected[i]==true }
        vm.run { vm.repository.database.withTransaction {
            val s=vm.repository.snapshot()
            picked.forEach { suggestion->
                if(s.tasks.none { it.projectId==p.id && it.title==suggestion.title }) {
                    val task=MovingTask(projectId=p.id,title=suggestion.title)
                    vm.repository.dao.task(task); vm.repository.database.operations().taskOption(TaskOptions(task.id,relativeDays=suggestion.daysBefore))
                    vm.repository.database.planning().save(TaskPlan(task.id,category=suggestion.category))
                }
            }
        } }; close()
    },tr(R.string.add_selected_tasks),valid=selected.values.any { it }) {
        Text(tr(R.string.templates_note)); suggestions.forEachIndexed { index,suggestion->Row {
            Checkbox(selected[index]==true,{ selected[index]=it }); Text(suggestion.title,Modifier.weight(1f))
        } }
    }
}

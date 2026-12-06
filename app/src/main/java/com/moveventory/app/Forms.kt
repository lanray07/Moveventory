package com.moveventory.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.moveventory.app.data.*
import com.moveventory.app.domain.*
import java.time.LocalDate

@Composable fun ProjectForm(project: Project? = null, onDismiss: () -> Unit, save: (String,String,String,String,String) -> Unit) {
    var name by remember { mutableStateOf(project?.name ?: "") }; var date by remember { mutableStateOf(project?.movingDate ?: "") }
    var planned by remember { mutableStateOf(project?.plannedBoxes?.toString() ?: "") }; var currency by remember { mutableStateOf(project?.currency ?: runCatching { java.util.Currency.getInstance(java.util.Locale.getDefault()).currencyCode }.getOrDefault("GBP")) }
    var budget by remember { mutableStateOf(project?.budget ?: "0.00") }
    val valid = name.isNotBlank() && (date.isBlank() || runCatching { LocalDate.parse(date) }.isSuccess) &&
        (planned.isBlank() || (planned.toIntOrNull() ?: 0) > 0) && runCatching { Money.parse(budget,currency); java.util.Currency.getInstance(currency) }.isSuccess
    FormDialog(tr(if(project == null) R.string.new_project else R.string.edit_project), onDismiss, { save(name.trim(), date, planned, currency, budget) }, valid = valid) {
        Field(tr(R.string.project_name), name, { name = it.take(100) }); Field(tr(R.string.moving_date), date, { date = it })
        Field(tr(R.string.planned_boxes), planned, { planned = it }, true); Field(tr(R.string.currency), currency, { currency = it.uppercase(java.util.Locale.ROOT) })
        Field(tr(R.string.budget), budget, { budget = it }, true)
    }
}

@Composable fun BoxForm(box: Box?, dismiss: () -> Unit, save: (String,String,String,String,Boolean,Boolean,Boolean,String) -> Unit) {
    var name by remember { mutableStateOf(box?.name ?: "") }; var prefix by remember { mutableStateOf(box?.code?.substringBefore('-') ?: "BOX") }
    var source by remember { mutableStateOf(box?.sourceRoom ?: "") }; var destination by remember { mutableStateOf(box?.destination ?: "") }
    var fragile by remember { mutableStateOf(box?.fragile ?: false) }; var heavy by remember { mutableStateOf(box?.heavy ?: false) }
    var first by remember { mutableStateOf(box?.openFirst ?: false) }; var notes by remember { mutableStateOf(box?.notes ?: "") }
    FormDialog(tr(if(box == null) R.string.new_box else R.string.edit), dismiss, { save(name.trim(), prefix, source, destination, fragile, heavy, first, notes) },
        valid = name.isNotBlank() && name.length <= 160 && Regex("[A-Z0-9]{1,12}").matches(prefix)) {
        Field(tr(R.string.box_name), name, { name = it }); if(box == null) Field(tr(R.string.prefix), prefix, { prefix = it.uppercase(java.util.Locale.ROOT) })
        Field(tr(R.string.source_room), source, { source = it }); Field(tr(R.string.destination), destination, { destination = it })
        Toggle(tr(R.string.fragile), fragile, { fragile = it }); Toggle(tr(R.string.heavy), heavy, { heavy = it }); Toggle(tr(R.string.open_first), first, { first = it })
        Field(tr(R.string.notes), notes, { notes = it })
    }
}

@Composable fun ItemForm(item: Item?, dismiss: () -> Unit, save: (String,Int,String,String,String) -> Unit) {
    var name by remember { mutableStateOf(item?.name ?: "") }; var quantity by remember { mutableStateOf(item?.quantity?.toString() ?: "1") }
    var category by remember { mutableStateOf(item?.category ?: "") }; var tags by remember { mutableStateOf(item?.tags ?: "") }; var description by remember { mutableStateOf(item?.description ?: "") }
    FormDialog(tr(R.string.new_item), dismiss, { save(name.trim(), quantity.toInt(), category, tags, description) },
        valid = name.isNotBlank() && name.length <= 160 && (quantity.toIntOrNull() ?: 0) in 1..1000000) {
        Field(tr(R.string.item_name), name, { name = it }); Field(tr(R.string.quantity), quantity, { quantity = it }, true)
        Field(tr(R.string.category), category, { category = it }); Field(tr(R.string.tags), tags, { tags = it }); Field(tr(R.string.description), description, { description = it })
    }
}

@Composable fun StatusForm(box: Box, dismiss: () -> Unit, save: (String,String,Boolean) -> Unit) {
    var status by remember { mutableStateOf(box.status) }; var location by remember { mutableStateOf(box.location) }
    var correction by remember { mutableStateOf(false) }
    FormDialog(tr(R.string.status_change), dismiss, { save(status, location, correction) }, valid = MovementPolicy.allowed(box.status, status, correction)) {
        Text(tr(R.string.confirm_status)); Choice(tr(R.string.status), status, BoxStatus.entries.map { it.name to statusText(it.name) }) { status = it }
        Field(tr(R.string.last_location), location, { location = it })
        Toggle(tr(R.string.correct_status), correction, { correction = it })
    }
}

@Composable fun TransferForm(item: Item, boxes: List<Box>, dismiss: () -> Unit, save: (String,Int) -> Unit) {
    var target by remember { mutableStateOf(boxes.firstOrNull()?.id ?: "") }; var quantity by remember { mutableStateOf(item.quantity.toString()) }
    FormDialog(tr(R.string.confirm_transfer), dismiss, { save(target, quantity.toInt()) },
        valid = target.isNotEmpty() && (quantity.toIntOrNull() ?: 0) in 1..item.quantity) {
        Text(item.name, style = MaterialTheme.typography.titleLarge); Text(tr(R.string.transfer_note))
        if(boxes.isEmpty()) Text(tr(R.string.no_other_box)) else Choice(tr(R.string.transfer_to), target, boxes.map { it.id to "${it.code} · ${it.name}" }) { target = it }
        Field(tr(R.string.quantity), quantity, { quantity = it }, true)
    }
}

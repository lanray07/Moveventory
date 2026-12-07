@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.moveventory.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.moveventory.app.data.*
import com.moveventory.app.domain.LabelLayout
import com.moveventory.app.labels.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class LabelPreviewResult(val bitmap: android.graphics.Bitmap? = null, val loading: Boolean = false)

@Composable fun labelCopy() = LabelCopy(tr(R.string.label_destination), tr(R.string.label_fragile), tr(R.string.label_heavy),
    tr(R.string.label_open_first), tr(R.string.label_private), tr(R.string.contents),tr(R.string.print_paper_mismatch),tr(R.string.print_failed))

@Composable fun LabelStudio(data: Snapshot, project: Project, back: () -> Unit, activity: MainActivity, initialBoxId: String? = null) {
    val boxes = data.boxes.filter { it.projectId == project.id && it.status != "ARCHIVED" }
    var selection by remember(project.id) { mutableStateOf(if(initialBoxId != null) setOf(initialBoxId) else boxes.map { it.id }.toSet()) }
    var format by remember { mutableStateOf("a4") }; var branding by remember { mutableStateOf(true) }
    var contents by remember { mutableStateOf(false) }; var notes by remember { mutableStateOf(false) }; var colour by remember { mutableStateOf(true) }
    var pw by remember { mutableStateOf("210") }; var ph by remember { mutableStateOf("297") }
    var lw by remember { mutableStateOf("92") }; var lh by remember { mutableStateOf("128") }
    var margin by remember { mutableStateOf("10") }; var gap by remember { mutableStateOf("6") }; var skip by remember { mutableStateOf("0") }
    var showSelection by remember { mutableStateOf(false) }; var showCustom by remember { mutableStateOf(false) }
    var confirmAction by remember { mutableStateOf<String?>(null) }; var previewIndex by remember { mutableIntStateOf(0) }
    val layout = runCatching {
        val base = when(format) { "letter" -> LabelLayout.letter(); "single" -> LabelLayout.single(); "custom" -> LabelLayout(pw.toFloat(), ph.toFloat(), lw.toFloat(), lh.toFloat(), margin.toFloat(), gap.toFloat()); else -> LabelLayout() }
        base.copy(startSlot = skip.toInt())
    }.getOrNull()
    val records = boxes.filter { it.id in selection }.map { box -> LabelRecord(box, data.items.filter { it.boxId == box.id }.joinToString("; ") { "${it.quantity} × ${it.name}" }) }
    val options = LabelOptions(branding, contents, notes, colour); val copy = labelCopy()
    val record = records.getOrNull(previewIndex.coerceAtMost((records.size - 1).coerceAtLeast(0)))
    val previewState by produceState(LabelPreviewResult(loading = true), record, records, layout, options, copy) {
        value = LabelPreviewResult(loading = true)
        value = if(record == null || layout == null) LabelPreviewResult() else withContext(Dispatchers.Default) {
            val bitmap = runCatching {
                // Validate every selected label before enabling a batch export, including long text.
                records.filter { it.box.id != record.box.id }.forEach {
                    LabelRenderer.labelBitmap(it, layout, options, copy, 40).recycle()
                }
                LabelRenderer.labelBitmap(record, layout, options, copy, 130)
            }.getOrNull()
            LabelPreviewResult(bitmap)
        }
    }
    val preview = previewState.bitmap
    DisposableEffect(preview) { onDispose { preview?.recycle() } }
    val header: @Composable () -> Unit = { TextButton(back) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null); Text(tr(R.string.back)) }; PageTitle(tr(R.string.labels), tr(R.string.labels_hint)); Text(tr(R.string.billing_preview), style = MaterialTheme.typography.bodySmall)
    }
    val controls: @Composable () -> Unit = { Panel {
            Row(verticalAlignment = Alignment.CenterVertically) { Text(countText(R.plurals.selected_boxes_count, records.size), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                TextButton({ showSelection = !showSelection }) { Text(tr(R.string.select_boxes)) } }
            if(showSelection) {
                TextButton({ selection = if(selection.size == boxes.size) emptySet() else boxes.map { it.id }.toSet() }) { Text(tr(R.string.select_all)) }
                boxes.forEach { box -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(box.id in selection, { checked -> selection = if(checked) selection + box.id else selection - box.id })
                    Text("${box.code} · ${box.name}", Modifier.weight(1f))
                } }
            }
            Choice(tr(R.string.paper), format, listOf("a4" to tr(R.string.a4), "letter" to tr(R.string.letter), "single" to tr(R.string.single), "custom" to tr(R.string.custom))) { format = it; skip = "0" }
            if(format == "custom") {
                TextButton({ showCustom = !showCustom }) { Text(tr(R.string.custom)) }
                if(showCustom) { Field(tr(R.string.paper_width), pw, { pw = it }, true); Field(tr(R.string.paper_height), ph, { ph = it }, true)
                    Field(tr(R.string.label_width), lw, { lw = it }, true); Field(tr(R.string.label_height), lh, { lh = it }, true)
                    Field(tr(R.string.margin), margin, { margin = it }, true); Field(tr(R.string.gap), gap, { gap = it }, true) }
            }
            Field(tr(R.string.start_slot), skip, { skip = it }, true)
            if(layout == null) Text(tr(R.string.invalid_layout), color = MaterialTheme.colorScheme.error)
            else if(records.isNotEmpty()) Text(tr(R.string.label_pages, layout.capacity, layout.pageCount(records.size)), style = MaterialTheme.typography.bodySmall)
        }
    }
    val privacyOptions: @Composable () -> Unit = { Panel {
            Toggle(tr(R.string.branding), branding, { branding = it }); Toggle(tr(R.string.room_colour), colour, { colour = it })
            Toggle(tr(R.string.include_contents), contents, { contents = it }); Toggle(tr(R.string.include_notes), notes, { notes = it })
            Text(tr(R.string.privacy_label), style = MaterialTheme.typography.bodySmall)
        }
    }
    val labelPreview: @Composable () -> Unit = { Panel {
            Text(tr(R.string.preview), style = MaterialTheme.typography.titleLarge)
            if(previewState.loading) CircularProgressIndicator()
            else if(preview != null) Image(preview.asImageBitmap(), tr(R.string.preview), Modifier.fillMaxWidth().heightIn(max = 500.dp))
            else Text(tr(if(records.isEmpty()) R.string.label_select else R.string.invalid_layout))
            if(records.size > 1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton({ previewIndex = (previewIndex - 1).coerceAtLeast(0) }, enabled = previewIndex > 0) { Icon(Icons.Outlined.ChevronLeft, tr(R.string.back)) }
                Text("${previewIndex.coerceAtMost(records.lastIndex) + 1} / ${records.size}")
                IconButton({ previewIndex = (previewIndex + 1).coerceAtMost(records.lastIndex) }, enabled = previewIndex < records.lastIndex) { Icon(Icons.Outlined.ChevronRight, tr(R.string.preview)) }
            }
            Text(tr(R.string.print_advice), style = MaterialTheme.typography.bodySmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ confirmAction = "pdf" }, enabled = preview != null && layout != null && records.isNotEmpty()) { Icon(Icons.Outlined.PictureAsPdf, null); Text(tr(R.string.export_pdf)) }
                OutlinedButton({ confirmAction = "print" }, enabled = preview != null && layout != null && records.isNotEmpty()) { Icon(Icons.Outlined.Print, null); Text(tr(R.string.print)) }
                OutlinedButton({ confirmAction = "png" }, enabled = preview != null && layout != null && records.isNotEmpty()) { Text(tr(R.string.export_png)) }
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if(maxWidth >= 900.dp) {
            Row(Modifier.fillMaxSize().padding(22.dp), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    item { header() }; item { controls() }; item { privacyOptions() }
                }
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) { item { labelPreview() } }
            }
        } else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item { header() }; item { controls() }; item { privacyOptions() }; item { labelPreview() }
        }
    }
    confirmAction?.let { action -> Confirm(tr(R.string.export_confirm), tr(R.string.export_warning), { confirmAction = null }) {
        val selected = if(action == "png" && record != null) listOf(record) else records
        if(layout != null && selected.isNotEmpty()) {
            val request = ExportRequest(selected, layout, options, copy)
            if(action == "print") activity.printLabels(request) else activity.export(request, action == "png")
        }
        confirmAction = null
    } }
}

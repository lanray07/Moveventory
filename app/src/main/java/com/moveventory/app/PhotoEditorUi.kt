package com.moveventory.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp

@Composable fun PhotoEditor(activity:MainActivity) {
    val photo=activity.photo ?: return
    var name by remember { mutableStateOf("") }; var condition by remember { mutableStateOf("GENERAL") }
    FormDialog(tr(R.string.photo_editor),{ activity.discardPhoto() },{ activity.savePhoto(name,condition) },tr(R.string.save_photo),valid=name.isNotBlank() && name.length<=160) {
        Image(photo.asImageBitmap(),tr(R.string.photo_editor),Modifier.fillMaxWidth().heightIn(max=320.dp))
        Text(tr(R.string.photo_note)); Field(tr(R.string.document_name),name,{ name=it })
        Choice(tr(R.string.plan_condition),condition,listOf("GENERAL","BEFORE","AFTER").map { it to optionLabel(it) }) { condition=it }
        OutlinedButton({ activity.transformPhoto(false) }) { Text(tr(R.string.rotate_photo)) }
        OutlinedButton({ activity.transformPhoto(true) }) { Text(tr(R.string.crop_photo)) }
        TextButton({ activity.retakePhoto() }) { Text(tr(R.string.retake_photo)) }
    }
}

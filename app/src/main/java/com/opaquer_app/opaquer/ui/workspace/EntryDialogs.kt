package com.opaquer_app.opaquer.ui.workspace

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.opaquer_app.opaquer.model.*
import kotlinx.coroutines.launch

@Composable
internal fun EntryDecisionDialog(prompt: EntryPrompt) = key(prompt) {
    var all by remember { mutableStateOf(false) }
    fun answer(choice: Decision) { prompt.result.complete(Answer(choice, all)) }
    fun dismiss() { prompt.result.complete(Answer(Decision.Skip)) }

    AlertDialog(
        onDismissRequest = ::dismiss,
        title = { Text(if (prompt.create) "Create destination folder?" else "Name already in use") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(prompt.path, maxLines = 4, overflow = TextOverflow.MiddleEllipsis)
                if (prompt.create) {
                    Text("This path doesn’t exist. Create it and move the item there?")
                } else {
                    Text(if (prompt.replace) "Replace the existing file or keep both copies?"
                        else "Folders cannot be replaced. Keep both to use a new name.")
                    if (prompt.batch) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .toggleable(all, role = Role.Checkbox) { all = it },
                            verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(all, onCheckedChange = null)
                            Text("Apply to all", Modifier.padding(start = 12.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (prompt.create) {
                Button(onClick = { answer(Decision.Create) }) { Text("Create and move") }
            } else {
                Column(Modifier.fillMaxWidth()) {
                    Button(onClick = { answer(Decision.KeepBoth) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Keep both")
                    }
                    TextButton(onClick = { answer(Decision.Skip) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Skip")
                    }
                    if (prompt.replace) {
                        TextButton(onClick = { answer(Decision.Replace) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Replace", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        },
        dismissButton = { if (prompt.create) TextButton(onClick = ::dismiss) { Text("Cancel") } }
    )
}

@Composable
internal fun EditEntryDialog(entry: EntryEdit, onEdit: suspend (EntryEdit, String) -> String?, dismiss: () -> Unit) {
    val moving = entry.action == EntryAction.Move
    val note = entry.action == EntryAction.Note
    var value by remember(entry) {
        mutableStateOf(when (entry.action) {
            EntryAction.Move -> entry.parent
            EntryAction.Rename -> entry.name
            EntryAction.Note -> entry.note.orEmpty()
        })
    }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!busy) dismiss() },
        title = { Text(if (note) entry.action.label else entry.action.label + if (entry.folder) " folder" else " file") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (moving || note) Text(entry.name, maxLines = 2, overflow = TextOverflow.MiddleEllipsis)
                OutlinedTextField(
                    value, { value = it; error = null }, enabled = !busy, singleLine = !note,
                    minLines = if (note) 4 else 1, maxLines = if (note) 9 else 1,
                    label = { Text(if (note) "Note" else if (moving) "Destination folder" else "New name") },
                    isError = error != null,
                    supportingText = { Text(error ?: when {
                        note -> "Leave blank to remove the note."
                        moving -> "Full path, e.g. /Photos/Trip"
                        else -> "Enter a name without /"
                    }) }
                )
            }
        },
        confirmButton = {
            Button(enabled = !busy && (note || value.isNotBlank()), onClick = {
                busy = true
                scope.launch {
                    error = onEdit(entry, value)
                    busy = false
                    if (error == null) dismiss()
                }
            }) { Text(if (note) "Save" else entry.action.label) }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = dismiss) { Text("Cancel") } }
    )
}

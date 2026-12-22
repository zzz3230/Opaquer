package com.opaquer_app.opaquer.ui.workspace

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.opaquer_app.opaquer.R
import com.opaquer_app.opaquer.model.ArchiveFile
import com.opaquer_app.opaquer.model.ArchiveViewModel
import com.opaquer_app.opaquer.model.EntryAction
import com.opaquer_app.opaquer.model.EntryEdit

@Composable
fun FileViewRoute(viewModel: ArchiveViewModel, filePath: String, onBack: () -> Unit) {
    var loaded by remember(viewModel, filePath) { mutableStateOf<Pair<ArchiveFile, ByteArray?>?>(null) }
    var failed by remember(viewModel, filePath) { mutableStateOf(false) }
    LaunchedEffect(viewModel, filePath) {
        try {
            loaded = viewModel.archiveIO {
                val file = checkNotNull(viewModel.getFileInfo(filePath))
                file to if (file.type.startsWith("image/", true)) viewModel.getFile(filePath) else null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
    }
    if (failed) {
        AlertDialog(onDismissRequest = onBack, title = { Text("Cannot read file") },
            confirmButton = { TextButton(onClick = onBack) { Text("Back") } })
    }
    val (file, content) = loaded ?: return
    var editing by remember(filePath) { mutableStateOf(false) }
    val menu: @Composable () -> Unit = {
        var expanded by remember { mutableStateOf(false) }
        Box {
            IconButton(onClick = { expanded = true }) {
                Icon(painterResource(R.drawable.baseline_more_vert_24), "More options")
            }
            DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(text = { Text("Edit note") }, onClick = {
                    expanded = false
                    editing = true
                })
            }
        }
    }
    if (editing) {
        val parent = filePath.substringBeforeLast('/').ifEmpty { "/" }
        val entry = EntryEdit(parent, file.fileName, false, EntryAction.Note, file.note)
        EditEntryDialog(entry, onEdit = { edit, value ->
            val error = viewModel.editEntry(edit, value)
            if (error == null) loaded = file.copy(note = value.takeUnless { it.isBlank() }) to content
            error
        }) { editing = false }
    }
    if (content != null) {
        ByteArrayImage(content, file.fileName, onBack, file.note, menu) { FileDetails(file, onBack, menu) }
    } else {
        FileDetails(file, onBack, menu)
    }
}

@Composable
private fun FileDetails(file: ArchiveFile, onBack: () -> Unit, menu: @Composable () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(onClick = onBack) {
                    Icon(painterResource(R.drawable.ic_up_folder), "Back", tint = MaterialTheme.colorScheme.primary)
                }
                menu()
            }
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 4.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Text(file.fileName, style = MaterialTheme.typography.titleLarge)
                HorizontalDivider()
                Detail("Size", "%,d bytes".format(file.size))
                Detail("Type", file.type.ifBlank { "application/octet-stream" })
                file.note?.let { Detail("Note", it) }
            }
        }
    }
}

@Composable
private fun Detail(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

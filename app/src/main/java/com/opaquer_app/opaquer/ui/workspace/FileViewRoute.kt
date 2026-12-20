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
    if (content != null) {
        ByteArrayImage(content, file.fileName, onBack) { FileDetails(file, onBack) }
    } else {
        FileDetails(file, onBack)
    }
}

@Composable
private fun FileDetails(file: ArchiveFile, onBack: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp)) {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_up_folder), "Back", tint = MaterialTheme.colorScheme.primary)
            }
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 4.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Text(file.fileName, style = MaterialTheme.typography.titleLarge)
                HorizontalDivider()
                Detail("Size", "%,d bytes".format(file.size))
                Detail("Type", file.type.ifBlank { "application/octet-stream" })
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

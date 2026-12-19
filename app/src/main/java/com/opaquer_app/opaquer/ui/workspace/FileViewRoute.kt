package com.opaquer_app.opaquer.ui.workspace

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.opaquer_app.opaquer.R
import com.opaquer_app.opaquer.model.ArchiveFile
import com.opaquer_app.opaquer.model.ArchiveViewModel

@Composable
fun FileViewRoute(viewModel: ArchiveViewModel, filePath: String, onBack: () -> Unit) {
    val file = remember(viewModel, filePath) { viewModel.getFileInfo(filePath) }
    if (file == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    if (file.type.startsWith("image/", ignoreCase = true)) {
        val content = remember(viewModel, filePath) { viewModel.getFile(filePath) }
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
                Icon(painterResource(R.drawable.ic_up_folder), "Back")
            }
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Text(file.fileName, style = MaterialTheme.typography.headlineSmall)
                Detail("Size", "%,d bytes".format(file.size))
                Detail("Type", file.type.ifBlank { "application/octet-stream" })
            }
        }
    }
}

@Composable
private fun Detail(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

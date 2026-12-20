package com.opaquer_app.opaquer.ui.workspace

import kotlinx.coroutines.launch

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opaquer_app.opaquer.R

@Composable
internal fun FolderHeader(name: String, path: String, onUp: () -> Unit, onExit: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onUp, enabled = path != "/") {
            Icon(painterResource(R.drawable.ic_up_folder), "Parent folder",
                tint = if (path == "/") MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
        }
        Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
            Text(name.ifBlank { "Archive" }, style = MaterialTheme.typography.titleMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(path, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.StartEllipsis)
        }
        IconButton(onClick = onExit) {
            Icon(painterResource(R.drawable.ic_exit_archive), "Save and exit archive", tint = MaterialTheme.colorScheme.primary)
        }
    }
    HorizontalDivider(Modifier.padding(horizontal = 12.dp))
}

@Composable
internal fun BoxScope.AddMenu(
    prefix: String,
    onFile: () -> Unit,
    onCreate: suspend (String) -> String?
) {
    var expanded by remember { mutableStateOf(false) }
    var creating by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = expanded) { expanded = false }
    if (expanded) {
        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.18f))
            .clickable(remember { MutableInteractionSource() }, indication = null,
                onClickLabel = "Close menu") { expanded = false })
    }
    Column(
        Modifier.align(Alignment.BottomEnd).padding(16.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AnimatedVisibility(expanded) {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AddOption("Folder", R.drawable.baseline_folder_24_orange) {
                    expanded = false
                    creating = true
                }
                AddOption("File", R.drawable.ic_file) {
                    expanded = false
                    onFile()
                }
            }
        }
        FloatingActionButton(
            onClick = { expanded = !expanded },
            shape = CircleShape, containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(56.dp).semantics {
                contentDescription = if (expanded) "Close menu" else "Add file or folder"
            }
        ) {
            Text(if (expanded) "×" else "+", fontSize = 30.sp, lineHeight = 32.sp)
        }
    }
    if (creating) NewFolderDialog(prefix, onCreate) { creating = false }
}

@Composable
private fun AddOption(label: String, icon: Int, onClick: () -> Unit) {
    Surface(onClick = onClick, color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(28.dp),
        shadowElevation = 3.dp) {
        Row(Modifier.padding(start = 16.dp, end = 5.dp).height(50.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(painterResource(icon), null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
            Text(label, color = MaterialTheme.colorScheme.onSurface)
            Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                Text("+", color = MaterialTheme.colorScheme.primary, fontSize = 24.sp)
            }
        }
    }
}

@Composable
private fun NewFolderDialog(prefix: String, onCreate: suspend (String) -> String?, dismiss: () -> Unit) {
    var input by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(prefix, TextRange(prefix.length)))
    }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    fun submit() {
        if (saving) return
        saving = true
        scope.launch {
            error = onCreate(input.text)
            saving = false
            if (error == null) dismiss()
        }
    }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("New folder") },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it; error = null },
                label = { Text("Folder path") },
                supportingText = { Text(error ?: "Edit the full path to create the folder elsewhere.") },
                isError = error != null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus)
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
        },
        confirmButton = { TextButton(onClick = ::submit) { Text("Create") } },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } }
    )
}

package com.opaquer_app.opaquer.ui.workspace

import com.opaquer_app.opaquerlib.archive.ArchiveStats
import android.annotation.SuppressLint
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.opaquer_app.opaquer.model.EntryAction
import com.opaquer_app.opaquer.model.EntryEdit
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.key
import com.opaquer_app.opaquer.model.FolderState
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.opaquer_app.opaquer.model.ArchiveFile
import com.opaquer_app.opaquer.model.ArchiveFilePreview
import com.opaquer_app.opaquer.ColdKeySecurity
import com.opaquer_app.opaquer.R
import com.opaquer_app.opaquer.model.ArchiveFolder
import com.opaquer_app.opaquer.model.ArchiveViewModel
import com.opaquer_app.opaquer.ui.theme.OpaquerTheme

@Composable
fun FilePreviewCard(
    fileName: String,
    preview: ArchiveFilePreview? = null,
    type: String = "",
    size: Long = 0L,
    isFolder: Boolean,
    note: String? = null,
    onOpen: (() -> Unit)? = null,
    onAction: (EntryAction) -> Unit = {}
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier)
            .padding(start = 20.dp, top = 10.dp, bottom = 10.dp)
    ) {
        val thumbnail = Modifier.size(48.dp).clip(MaterialTheme.shapes.small)
        if (!isFolder && preview != null) {
            Image(preview.painter, null, thumbnail, contentScale = ContentScale.Crop)
        } else {
            Icon(
                painterResource(when {
                    isFolder -> R.drawable.baseline_folder_24_orange
                    type.startsWith("audio/", true) -> R.drawable.ic_audio
                    else -> R.drawable.ic_file
                }),
                contentDescription = null,
                modifier = thumbnail.background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(if (isFolder) 5.dp else 9.dp),
                tint = if (isFolder) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
            )
        }

        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(
                fileName,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis
            )
            val format = when {
                type.startsWith("audio/", true) -> "Audio"
                type.startsWith("video/", true) -> "Video"
                type.isBlank() || type == "application/octet-stream" ->
                    fileName.substringAfterLast('.', "File").uppercase()
                else -> type.substringAfter('/').uppercase()
            }
            val summary = if (isFolder) "Folder" else "$format · ${Formatter.formatShortFileSize(LocalContext.current, size)}"
            Text(
                if (note.isNullOrBlank()) summary else "$summary · " + note.take(160).replace('\n', ' ').replace('\r', ' '),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box {
            var expanded by remember { mutableStateOf(false) }
            IconButton(onClick = { expanded = true }) {
                Icon(painterResource(R.drawable.baseline_more_vert_24), "More options for $fileName")
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                EntryAction.entries.filterNot { isFolder && it == EntryAction.Note }.forEach { action ->
                    DropdownMenuItem(text = { Text(action.label) }, onClick = {
                        expanded = false
                        onAction(action)
                    })
                }
            }
        }
    }
    HorizontalDivider(Modifier.padding(horizontal = 12.dp))
}

@SuppressLint("ResourceType")
@Preview(showBackground = true, showSystemUi = true)
@Composable
fun Previewer() {
    OpaquerTheme {
        Box(Modifier.statusBarsPadding()) {
            BrowserScreen(
                {},
                {},
                {},
                archiveName = "Arc",
                folder = FolderState(
                    files = listOf(ArchiveFile("New file", ArchiveFilePreview(painterResource(R.drawable.cat)), "image/png", 1L)),
                    folders = listOf(ArchiveFolder("New folder"))
                )
            )
        }
    }
}

enum class BrowserTab(val label: String, val iconRes: Int) {
    BROWSER("Browser", R.drawable.ic_folder),
    SETTINGS("Settings", R.drawable.ic_settings)
}

@Composable
fun ArchiveFileList(
    folder: FolderState,
    onOpenFolder: (String) -> Unit,
    onOpenFile: (String) -> Unit,
    onEdit: suspend (EntryEdit, String) -> String?,
) {
    key(folder.path) {
        var editing by remember { mutableStateOf<EntryEdit?>(null) }
        editing?.let { EditEntryDialog(it, onEdit) { editing = null } }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 100.dp)) {
            if (folder.folders.isEmpty() && folder.files.isEmpty()) {
                item { Text("Empty folder", Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(folder.folders, key = { "folder:" + it.folderName }) { item ->
                FilePreviewCard(item.folderName, isFolder = true, onOpen = { onOpenFolder(item.folderName) },
                    onAction = { editing = EntryEdit(folder.path, item.folderName, true, it) })
            }
            items(folder.files, key = { "file:" + it.fileName }) { file ->
                FilePreviewCard(
                    file.fileName, file.preview, file.type, file.size,
                    isFolder = false,
                    note = file.note,
                    onOpen = { onOpenFile(folder.prefix + file.fileName) },
                    onAction = { editing = EntryEdit(folder.path, file.fileName, false, it, file.note) }
                )
            }
        }
    }
}

@Composable
fun BrowserScreen(
    onExit: () -> Unit,
    onAddFileClick: () -> Unit,
    onOpenFile: (String) -> Unit,
    archiveName: String = "Archive",
    folder: FolderState = FolderState(),
    onOpenFolder: (String) -> Unit = {},
    onUp: () -> Unit = {},
    onCreateFolder: suspend (String) -> String? = { null },
    onEdit: suspend (EntryEdit, String) -> String? = { _, _ -> null },
    stats: ArchiveStats? = null,
    busy: Boolean = false,
    onSave: () -> Unit = {},
    onDiscard: () -> Unit = {},
    snackbarHost: SnackbarHostState = remember { SnackbarHostState() }
) {
    var selectedTab by rememberSaveable { mutableStateOf(BrowserTab.BROWSER) }

    BackHandler {
        if (selectedTab == BrowserTab.SETTINGS) selectedTab = BrowserTab.BROWSER
        else onUp()
    }

    val lightItemColors = NavigationSuiteDefaults.itemColors(
        navigationBarItemColors = NavigationBarItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.primary,
            selectedTextColor = MaterialTheme.colorScheme.primary,
            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    )

    NavigationSuiteScaffold(
        containerColor = MaterialTheme.colorScheme.background,
        navigationSuiteColors = NavigationSuiteDefaults.colors(
            navigationBarContainerColor = MaterialTheme.colorScheme.surface
        ),
        navigationSuiteItems = {
            BrowserTab.entries.forEach { tab ->
                item(
                    selected = tab == selectedTab,
                    onClick = { selectedTab = tab },
                    icon = {
                        Icon(
                            painter = painterResource(tab.iconRes),
                            contentDescription = tab.label,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    label = {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    colors = lightItemColors
                )
            }
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when (selectedTab) {
                BrowserTab.BROWSER -> {
                    Column(Modifier.fillMaxSize().statusBarsPadding()) {
                        FolderHeader(archiveName, folder.path, onUp, onExit)
                        ArchiveFileList(folder, onOpenFolder, onOpenFile, onEdit)
                    }
                    AddMenu(folder.prefix, onAddFileClick, onCreateFolder)
                }
                BrowserTab.SETTINGS -> stats?.let {
                    val securityLevel by produceState<Int?>(initialValue = null) {
                        value = ColdKeySecurity.getMasterKeySecurityLevel()
                    }
                    SettingsScreenContent(it, busy, onSave, onDiscard, masterKeySecurityLevel = securityLevel)
                }
            }
            SnackbarHost(snackbarHost, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
fun BrowserRoute(
    viewModel: ArchiveViewModel,
    onBack: () -> Unit,
    onOpenFile: (String) -> Unit
) {

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        viewModel.importFiles(uris)
    }

    val stats by viewModel.stats.collectAsStateWithLifecycle()
    if (stats == null && !viewModel.isArchiveOpen()) {
        LaunchedEffect("closed") { onBack() }
        return
    }
    val folder by viewModel.folder.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    val error by viewModel.importError.collectAsStateWithLifecycle()
    LaunchedEffect(error) {
        error?.let {
            snackbarHost.showSnackbar(it)
            viewModel.clearImportError()
        }
    }

    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    fun navigateFolder(action: () -> Unit) {
        if (!busy) scope.launch {
            viewModel.archiveIO { if (viewModel.isArchiveOpen()) action() }
        }
    }

    fun archiveAction(close: Boolean, save: Boolean = true) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                viewModel.archiveIO {
                    if (close) viewModel.closeArchive(save) else viewModel.saveArchive()
                }
                // Clearing stats triggers navigation after closing.
                if (!close) {
                    busy = false
                    snackbarHost.showSnackbar("Archive saved")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                busy = false
                snackbarHost.showSnackbar(if (save) "Could not save. Check folder access and free space, then retry."
                    else "Could not close the archive. Please retry.")
            }
        }
    }

    BrowserScreen(
        busy = busy,
        onExit = { archiveAction(close = true) },
        onSave = { archiveAction(close = false) },
        onDiscard = { archiveAction(close = true, save = false) },
        onAddFileClick = {
            if (!busy) filePicker.launch("*/*")
        },
        onOpenFile = { if (!busy) onOpenFile(it) },
        archiveName = viewModel.getArchiveName(),
        folder = folder,
        onOpenFolder = { name -> navigateFolder { viewModel.openFolder(name) } },
        onEdit = viewModel::editEntry,
        onUp = { navigateFolder { viewModel.goUp() } },
        onCreateFolder = { path ->
            viewModel.archiveIO {
                if (viewModel.isArchiveOpen()) viewModel.createFolder(path) else "Archive closed"
            }
        },
        stats = stats,
        snackbarHost = snackbarHost
    )
}

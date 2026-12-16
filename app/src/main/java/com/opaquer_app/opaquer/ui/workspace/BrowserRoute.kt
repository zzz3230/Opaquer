package com.opaquer_app.opaquer.ui.workspace

import android.annotation.SuppressLint
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Color.Companion.Cyan
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.opaquer_app.opaquer.model.ArchiveFile
import com.opaquer_app.opaquer.model.ArchiveFilePreview
import com.opaquer_app.opaquer.R
import com.opaquer_app.opaquer.model.ArchiveFolder
import com.opaquer_app.opaquer.model.ArchiveViewModel
import com.opaquer_app.opaquer.ui.theme.OpaquerTheme
import com.opaquer_app.opaquer.ui.theme.Pink40
import com.opaquer_app.opaquer.ui.theme.SmallFontSize
import com.opaquer_app.opaquer.ui.theme.StandardFontSize

@Composable
fun FilePreviewCard(
    fileName: String,
    preview: ArchiveFilePreview? = null,
    type: String = "",
    size: Long = 0L,
    isFolder: Boolean,
    onOpen: (() -> Unit)? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(5.dp)
            .then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier)
            .padding(5.dp)
    ) {

        Image(
            painter =
                if (isFolder) painterResource(R.drawable.baseline_folder_24_orange)
                else preview?.painter ?: painterResource(R.drawable.ic_file),
            contentDescription = "",
            modifier = Modifier
                .size(56.dp)
        )

        Column(
            Modifier
                .weight(1f)
                .padding(5.dp)
        ) {

            Text(
                fileName,
                style = TextStyle(
                    brush = Brush.linearGradient(
                        colors = listOf(Cyan, Color.Blue, Color.Magenta)
                    )
                ),
                fontSize = StandardFontSize,
            )
            Text(
                if (isFolder) "Folder" else "$type, $size bytes",
                fontSize = SmallFontSize,
                color = Pink40
            )
        }


        Button(
            enabled = onOpen != null,
            onClick = { onOpen?.invoke() },
            shape = androidx.compose.foundation.shape.RoundedCornerShape(5.dp),
        ) {
            Image(
                painterResource(R.drawable.baseline_more_vert_24),
                contentDescription = "more"
            )
        }
    }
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
                "Arc",
                listOf(
                    ArchiveFile(
                        "New file",
                        ArchiveFilePreview(painterResource(R.drawable.cat)),
                        "image/png",
                        1L
                    )
                ),
                folders = listOf(
                    ArchiveFolder(
                        "New folder"
                    )
                )
            )
        }
    }
}

enum class BrowserTab(val label: String, val iconRes: Int) {
    BROWSER("Browser", R.drawable.ic_home),
    SETTINGS("Settings", R.drawable.ic_favorite)
}

@Composable
fun ArchiveFileList(
    archiveName: String,
    files: List<ArchiveFile>,
    folders: List<ArchiveFolder>,
    onOpenImageViewScreen: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .padding(2.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center
    ) {
        Text(archiveName)

        for (file in files) {
            FilePreviewCard(
                file.fileName,
                file.preview,
                file.type,
                file.size,
                isFolder = false,
                onOpen = if (file.type.startsWith("image/") && file.preview != null) {
                    { onOpenImageViewScreen(file.fileName) }
                } else null
            )
        }
        for (folder in folders) {
            FilePreviewCard(
                folder.folderName,
                isFolder = true
            )
        }
    }
}

@Composable
fun SettingsScreenContent(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Settings",
            fontSize = StandardFontSize,
            style = TextStyle(
                brush = Brush.linearGradient(
                    colors = listOf(Cyan, Color.Blue, Color.Magenta)
                )
            )
        )
    }
}

@Composable
fun BrowserScreen(
    onBack: () -> Unit,
    onAddFileClick: () -> Unit,
    onOpenImageViewScreen: (String) -> Unit,
    archiveName: String = "Archive",
    files: List<ArchiveFile> = emptyList(),
    folders: List<ArchiveFolder> = emptyList(),
    snackbarHost: SnackbarHostState = remember { SnackbarHostState() }
) {
    var selectedTab by rememberSaveable { mutableStateOf(BrowserTab.BROWSER) }

    val lightItemColors = NavigationSuiteDefaults.itemColors(
        navigationBarItemColors = NavigationBarItemDefaults.colors(
            selectedIconColor = Color(0xFF007AFF),
            selectedTextColor = Color(0xFF007AFF),
            indicatorColor = Color(0xFF007AFF).copy(alpha = 0.15f),
            unselectedIconColor = Color(0xFF757575),
            unselectedTextColor = Color(0xFF757575)
        )
    )

    NavigationSuiteScaffold(
        containerColor = Color.White,
        navigationSuiteColors = NavigationSuiteDefaults.colors(
            navigationBarContainerColor = Color(0xFFF2F4F7)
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
                            fontSize = 12.sp
                        )
                    },
                    colors = lightItemColors
                )
            }
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when (selectedTab) {
                BrowserTab.BROWSER -> ArchiveFileList(
                    archiveName = archiveName,
                    files = files,
                    folders = folders,
                    onOpenImageViewScreen = onOpenImageViewScreen
                )
                BrowserTab.SETTINGS -> SettingsScreenContent()
            }

            FloatingActionButton(
                onClick = onAddFileClick,
                modifier = Modifier
                    .padding(32.dp)
                    .align(Alignment.BottomEnd)
            ) {
                Text("+", fontSize = 28.sp)
            }
            SnackbarHost(snackbarHost, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
fun BrowserRoute(
    viewModel: ArchiveViewModel,
    onBack: () -> Unit,
    onOpenImageViewScreen: (String) -> Unit
) {

    LaunchedEffect(Unit) {
        if (!viewModel.isArchiveOpen()) {
            onBack()
        }
    }


    val ctx = LocalContext.current
    BackHandler {
        if (viewModel.isArchiveOpen()) {
            val num = viewModel.closeArchive()
            Toast.makeText(
                ctx,
                "Seq $num",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            Toast.makeText(
                ctx,
                "Auto",
                Toast.LENGTH_SHORT
            ).show()
        }
        onBack()
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        viewModel.importFiles(ctx.applicationContext.contentResolver, uris)
    }

    val files by viewModel.files.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }
    val error by viewModel.importError.collectAsStateWithLifecycle()
    LaunchedEffect(error) {
        error?.let {
            snackbarHost.showSnackbar(it)
            viewModel.clearImportError()
        }
    }

    BrowserScreen(
        onBack,
        onAddFileClick = {
            filePicker.launch("*/*")
        },
        onOpenImageViewScreen = onOpenImageViewScreen,
        archiveName = viewModel.getArchiveName(),
        files = files,
        snackbarHost = snackbarHost
    )
}

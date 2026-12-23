package com.opaquer_app.opaquer.ui.entry

import android.content.ClipData
import android.content.ClipboardManager
import android.net.Uri
import android.os.PersistableBundle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.fragment.app.FragmentActivity
import com.opaquer_app.opaquer.ColdKeySecurity
import com.opaquer_app.opaquer.EncryptedColdKey
import com.opaquer_app.opaquer.R
import com.opaquer_app.opaquer.model.ArchiveViewModel
import com.opaquer_app.opaquer.ui.theme.OpaquerTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import java.security.KeyStore
import java.security.SecureRandom

@Composable
fun OrDivider() {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        HorizontalDivider(Modifier.weight(1f))
        Text("OR", Modifier.padding(10.dp, 0.dp), style = MaterialTheme.typography.bodyLarge)
        HorizontalDivider(Modifier.weight(1f))
    }
}

@Composable
fun StatisticsScreen(onClose: () -> Unit, stats: String) {
    Dialog(onDismissRequest = onClose) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp)
            ) {
                Text(stats, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}


fun stringToBytes(str: String, bytesMode: Boolean): ByteArray? {
    return if (bytesMode) {
        try {
            str.hexToByteArray()
        } catch (ex: IllegalArgumentException) {
            null
        }
    } else {
        str.toByteArray(Charsets.UTF_8)
    }
}

internal fun coldKeyPreview(digest: ByteArray): String =
    digest.toHexString(0, 8, HexFormat.UpperCase)

@Composable
fun ColdKeyPromptScreen(
    onClose: () -> Unit,
    onColdKeyUpdate: (String, ByteArray) -> Unit
) {

    // Keep key material out of Android's saved instance state.
    val coldKeyState = remember { TextFieldState() }
    val nameState = rememberTextFieldState()
    var bytesMode by remember { mutableStateOf(true) }
    var generating by remember { mutableStateOf(false) }
    val context = LocalContext.current

    if (generating) {
        ColdKeyGeneratorDialog(
            onDismiss = { generating = false },
            onGenerated = { hex ->
                bytesMode = true
                coldKeyState.setTextAndPlaceCursorAtEnd(hex)
                generating = false
            }
        )
        return
    }

    Dialog(onDismissRequest = onClose) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp)
            ) {
                Text("Cold key setup", Modifier.padding(bottom = 12.dp), style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    nameState,
                    placeholder = { Text("Key name") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(5.dp)
                )

                OutlinedTextField(
                    coldKeyState,
                    lineLimits = TextFieldLineLimits.MultiLine(3, 32),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(5.dp)
                )

                val input = coldKeyState.text.toString()
                val digest = remember(input, bytesMode) {
                    stringToBytes(input, bytesMode)
                        ?.takeIf { it.isNotEmpty() }
                        ?.let(ColdKeySecurity::normalizeColdKey)
                }
                Text(when {
                    digest != null -> "SHA-256: ${coldKeyPreview(digest)}"
                    input.isEmpty() -> "SHA-256: —"
                    else -> "Invalid HEX"
                })

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start
                ) {
                    Switch(bytesMode, { bytesMode = !bytesMode })
                    Text("Bytes mode", modifier = Modifier.padding(start = 5.dp))
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { generating = true }, modifier = Modifier.weight(1f)) {
                        Text("Generate")
                    }
                    OutlinedButton(
                        enabled = digest != null,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val clip = ClipData.newPlainText("Cold key", input)
                            clip.description.extras = PersistableBundle().apply {
                                putBoolean("android.content.extra.IS_SENSITIVE", true)
                            }
                            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
                        }
                    ) { Text("Copy") }
                }

                Button(
                    onClick = {
                        if (digest != null) {
                            onColdKeyUpdate(nameState.text.toString().trim(), digest)
                            onClose()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = digest != null &&
                        nameState.text.run { isNotBlank() && trim().length in 2..32 }
                ) {
                    Text("Save")
                }
            }
        }
    }
}

@Composable
fun DataFolderSelectScreen(
    name: String?,
    enabled: Boolean,
    onClear: () -> Unit,
    onFolderSelected: (Uri) -> Unit
){
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            onFolderSelected(uri)
        }
    }

    var showMenu by remember(name, enabled) { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth()
            .padding(start = 16.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painterResource(R.drawable.ic_folder), null, Modifier.size(28.dp),
            tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text("Storage folder", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(name ?: "Select folder", maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
        }
        Box {
            IconButton(enabled = enabled, onClick = { showMenu = true }) {
                Icon(painterResource(R.drawable.ic_chevron_right), "Folder options")
            }
            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                DropdownMenuItem(
                    text = { Text(if (name == null) "Select folder" else "Change folder") },
                    onClick = {
                        showMenu = false
                        launcher.launch(null)
                    }
                )
                if (name != null) {
                    DropdownMenuItem(
                        text = { Text("Forget folder") },
                        onClick = {
                            showMenu = false
                            onClear()
                        }
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun Previewer() {
    OpaquerTheme {
        Box(Modifier.statusBarsPadding()) {
            GreetingScreen(
                { true },
                {},
                { name, value -> },
                {},
                {},
                "",
                "1234",
                storageName = "Opaquer"
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GreetingScreen(
    onOpenArchive: suspend (CharArray) -> Boolean,
    onCreateArchive: suspend (CharArray) -> Unit,
    onColdKeyUpdate: suspend (String?, ByteArray?) -> Unit,
    onDataFolderSelected: suspend (Uri) -> Unit,
    onClearDataFolder: suspend () -> Unit,
    stats: String,
    coldKeyPreview: String?,
    storageName: String? = null,
    loading: Boolean = false
) {
    var isStatisticsDialogOpen by rememberSaveable { mutableStateOf(false) }

    val passwordState = rememberTextFieldState()
    var showPassword by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var isColdKeyPromptScreenOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember(coldKeyPreview) { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val canAccessArchive = coldKeyPreview != null && storageName != null && !loading && !busy

    fun runAction(action: suspend () -> Unit) {
        if (loading || busy) return
        busy = true
        scope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                snackbarHostState.currentSnackbarData?.dismiss()
                scope.launch {
                    snackbarHostState.showSnackbar(
                        message = e.message ?: "Cold key unavailable",
                        duration = SnackbarDuration.Short
                    )
                }
            } finally {
                busy = false
            }
        }
    }

    fun submit(create: Boolean) {
        if (!canAccessArchive) return
        runAction {
            val password = with(passwordState.text) { CharArray(length) { this[it] } }
            try {
                if (create) {
                    onCreateArchive(password)
                } else {
                    check(onOpenArchive(password)) { "Archive not found" }
                }
                passwordState.clearText()
                passwordState.undoState.clearHistory()
            } finally {
                password.fill('\u0000')
            }
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {

        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.SpaceBetween
        ) {

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Button(
                    onClick = { isStatisticsDialogOpen = true },
                    modifier = Modifier.align(Alignment.End),
                    shape = MaterialTheme.shapes.extraSmall
                ) {
                    Icon(painterResource(R.drawable.ic_stats), null, Modifier.size(20.dp))
                }

                Text("Hello!", Modifier.padding(top = 4.dp, bottom = 18.dp),
                    style = MaterialTheme.typography.headlineLarge)

                OutlinedTextField(
                    passwordState,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                    placeholder = { Text("Enter password") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    outputTransformation = {
                        if (!showPassword) {
                            for (i in 0 until length) replace(i, i + 1, "•")
                        }
                    },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                painterResource(if (showPassword) R.drawable.ic_eye_off else R.drawable.ic_eye),
                                if (showPassword) "Hide password" else "Show password"
                            )
                        }
                    }
                )

                Row(
                    Modifier.padding(horizontal = 18.dp, vertical = 8.dp).heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_info),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(when {
                        loading -> "Checking storage…"
                        storageName == null -> "Select a storage folder to continue"
                        coldKeyPreview == null -> "Set a cold key to continue"
                        else -> "Cold key is protected"
                    })
                }


                Button(
                    enabled = canAccessArchive,
                    onClick = { submit(create = false) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text("Open")
                }

                OrDivider()

                OutlinedButton(
                    enabled = canAccessArchive,
                    onClick = { submit(create = true) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    border = BorderStroke(1.5.dp, if (canAccessArchive) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text("Create archive")
                }
            }

            Column(
                Modifier
                    .navigationBarsPadding()
                    .padding(16.dp)
            ) {
                DataFolderSelectScreen(
                    name = storageName,
                    enabled = !loading && !busy,
                    onClear = { runAction { onClearDataFolder() } },
                    onFolderSelected = { uri -> runAction { onDataFolderSelected(uri) } }
                )

                HorizontalDivider(Modifier.padding(horizontal = 4.dp, vertical = 8.dp))

                Column() {
                    Row(Modifier.padding(start = 4.dp, bottom = 4.dp)) {
                        Text("COLD KEY ")
                        Text(coldKeyPreview ?: "", fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (coldKeyPreview != null) {
                            Button(
                                enabled = !busy && !loading,
                                onClick = {
                                    isColdKeyPromptScreenOpen = true
                                }, modifier = Modifier.weight(1f)
                            ) {
                                Text("Update")
                            }
                            Button(
                                enabled = !busy && !loading,
                                onClick = {
                                    confirmDelete = true
                                }, modifier = Modifier.weight(1f)
                            ) {
                                Text("Delete")
                            }
                        } else {
                            Button(
                                enabled = !busy && !loading,
                                onClick = {
                                    isColdKeyPromptScreenOpen = true
                                }, modifier = Modifier.weight(1f)
                            ) {
                                Text("Set")
                            }
                        }
                    }
                }
            }

            if (confirmDelete && coldKeyPreview != null) {
                AlertDialog(
                    onDismissRequest = { confirmDelete = false },
                    title = { Text("Delete cold key \"$coldKeyPreview\"?") },
                    text = {
                        Text("This removes the saved key from this device.")
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            confirmDelete = false
                            runAction { onColdKeyUpdate(null, null) }
                        }) {
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { confirmDelete = false }) {
                            Text("Cancel")
                        }
                    }
                )
            }

            if (isColdKeyPromptScreenOpen) {
                ColdKeyPromptScreen(
                    { isColdKeyPromptScreenOpen = false },
                    { name, key -> runAction { onColdKeyUpdate(name, key) } }
                )
            }

            if (isStatisticsDialogOpen) {
                StatisticsScreen(
                    { isStatisticsDialogOpen = false },
                    stats
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
        )
    }
}

@Composable
fun GreetingRoute(
    viewModel: ArchiveViewModel,
    onOpenArchiveScreen: () -> Unit
) {

    val activity = LocalActivity.current as FragmentActivity
    var loading by remember { mutableStateOf(true) }
    var keyName by remember { mutableStateOf<String?>(null) }
    var keyError by remember { mutableStateOf<String?>(null) }
    val storageName by viewModel.storageName.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        if (viewModel.isArchiveOpen()) {
            onOpenArchiveScreen()
        } else {
            try {
                keyName = viewModel.getEncryptedColdKey()?.name
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                keyError = "Cannot read saved cold key"
            }
            try {
                viewModel.dataFolder()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                keyError = "Cannot access storage. Select the folder again."
            } finally {
                loading = false
            }
        }
    }

    keyError?.let { message ->
        Dialog(onDismissRequest = { keyError = null }) {
            Surface(shape = MaterialTheme.shapes.large) { Text(message, Modifier.padding(20.dp)) }
        }
    }

    suspend fun withColdKey(action: (ByteArray) -> Boolean): Boolean {
        val key = viewModel.getColdKey(activity) ?: run {
            keyName = null
            error("Set a cold key to continue")
        }
        return try {
            viewModel.archiveIO { action(key) }.also { if (it) onOpenArchiveScreen() }
        } finally {
            key.fill(0)
        }
    }

    GreetingScreen(
        onOpenArchive = { password ->
            withColdKey { viewModel.openArchive(password, it) }
        },
        onCreateArchive = { password ->
            withColdKey {
                viewModel.createArchive(password, it)
                true
            }
        },
        onColdKeyUpdate = { name, key ->
            viewModel.updateColdKey(activity, name, key)
            keyName = name
        },
        onDataFolderSelected = {
            viewModel.dataFolder(it)
        },
        onClearDataFolder = viewModel::clearDataFolder,
        stats = if (storageName == null) "Select a storage folder" else viewModel.storageSummary(),
        storageName = storageName,
        coldKeyPreview = keyName,
        loading = loading
    )

}


@Composable
fun BiometricTestScreen() {
    val activity = LocalActivity.current as FragmentActivity

    val coldKey = remember {
        ByteArray(32).also { SecureRandom().nextBytes(it) }
    }

    var encrypted by remember {
        mutableStateOf<EncryptedColdKey?>(null)
    }

    var decrypted by remember {
        mutableStateOf<ByteArray?>(null)
    }

    var status by remember {
        mutableStateOf("Waiting...")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Original key:")
        Text(coldKey.contentToString())

        Button(
            onClick = {
                try {
                    val store = KeyStore.getInstance("AndroidKeyStore")
                    store.load(null)

                    if (!store.containsAlias(ColdKeySecurity.KEY_ALIAS)) {
                        ColdKeySecurity.getOrCreateMasterKey(activity)
                        status = "Master key generated"
                    } else {
                        status = "Master key already exists"
                    }
                } catch (e: Exception) {
                    status = e.toString()
                }
            }
        ) {
            Text("Generate master key")
        }

        Button(
            onClick = {
                try {
                    ColdKeySecurity.saveColdKey(
                        activity = activity,
                        coldKey = ColdKeySecurity.normalizeColdKey(coldKey),
                        keyName = "Test",
                        onSuccess = {
                            encrypted = it
                            decrypted = null
                            status = "Encrypted successfully"
                        },
                        onError = {
                            status = it
                        }
                    )
                } catch (e: Exception) {
                    status = e.toString()
                }
            }
        ) {
            Text("Encrypt")
        }

        Text("Encrypted key:")
        Text(encrypted?.ciphertext?.contentToString() ?: "null")

        Text("IV:")
        Text(encrypted?.iv?.contentToString() ?: "null")

        Button(
            enabled = encrypted != null,
            onClick = {
                try {
                    ColdKeySecurity.loadColdKey(
                        activity = activity,
                        encrypted = encrypted!!,
                        onSuccess = {
                            decrypted = it
                            status = if (ColdKeySecurity.normalizeColdKey(coldKey).contentEquals(it)) {
                                "SUCCESS: SHA-256 matches"
                            } else {
                                "ERROR: Keys are different"
                            }
                        },
                        onError = {
                            status = it
                        }
                    )
                } catch (e: Exception) {
                    status = e.toString()
                }
            }
        ) {
            Text("Decrypt")
        }

        Text("Decrypted SHA-256:")
        Text(decrypted?.contentToString() ?: "null")

        HorizontalDivider()

        Text(status)
    }
}

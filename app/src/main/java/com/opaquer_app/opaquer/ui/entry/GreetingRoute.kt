package com.opaquer_app.opaquer.ui.entry

import android.net.Uri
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
import androidx.compose.foundation.layout.mandatorySystemGesturesPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.TextField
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.fragment.app.FragmentActivity
import com.opaquer_app.opaquer.ColdKeySecurity
import com.opaquer_app.opaquer.EncryptedColdKey
import com.opaquer_app.opaquer.R
import com.opaquer_app.opaquer.model.ArchiveViewModel
import com.opaquer_app.opaquer.ui.theme.LargeFontSize
import com.opaquer_app.opaquer.ui.theme.OpaquerTheme
import com.opaquer_app.opaquer.ui.theme.StandardFontSize
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import java.security.KeyStore
import java.security.SecureRandom

@Composable
fun OrDivider() {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        HorizontalDivider(Modifier.weight(1f), thickness = 3.dp)
        Text("OR", Modifier.padding(10.dp, 0.dp), fontSize = StandardFontSize)
        HorizontalDivider(Modifier.weight(1f), thickness = 3.dp)
    }
}

@Composable
fun StatisticsScreen(onClose: () -> Unit, stats: String) {
    Dialog(onDismissRequest = onClose) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(10.dp)
            ) {
                Text(stats)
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

    val coldKeyState = rememberTextFieldState()
    val nameState = rememberTextFieldState()
    var bytesMode by remember { mutableStateOf(true) }

    Dialog(onDismissRequest = onClose) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(10.dp)
            ) {
                Text("Cold key setup", modifier = Modifier.padding(5.dp))
                TextField(
                    nameState,
                    placeholder = { Text("Key name") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(5.dp)
                )

                TextField(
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

                Button(
                    onClick = {
                        if (digest != null) {
                            onColdKeyUpdate(nameState.text.toString().trim(), digest)
                            onClose()
                        }
                    },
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

    Column {
        Text(name ?: "Select a storage folder", maxLines = 2)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(enabled = enabled, onClick = { launcher.launch(null) }) {
                Text(if (name == null) "Select folder" else "Change folder")
            }
            if (name != null) {
                TextButton(enabled = enabled, onClick = onClear) {
                    Text("Forget folder")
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
                "123k"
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

    Box(Modifier.fillMaxSize()) {

        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.SpaceBetween
        ) {

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .padding(10.dp)
            ) {

                Button(
                    onClick = { isStatisticsDialogOpen = true },
                    Modifier.align(Alignment.End),
                    shape = RoundedCornerShape(5.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    )
                ) {
                    Text("Stats")
                }

                Text("Hello!", fontSize = LargeFontSize)

                OutlinedTextField(
                    passwordState,
                    textStyle = TextStyle(fontSize = StandardFontSize),
                    label = { Text("Enter password") }
                )

                Row(

                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_info),
                        contentDescription = "info"
                    )
                    Text(when {
                        loading -> "Checking storage…"
                        storageName == null -> "Select a storage folder to continue"
                        coldKeyPreview == null -> "Set a cold key to continue"
                        else -> "Cold key is protected"
                    })
                }


                Button(enabled = canAccessArchive, onClick = { submit(create = false) }) {
                    Text("Open", fontSize = StandardFontSize)
                }

                OrDivider()

                Button(enabled = canAccessArchive, onClick = { submit(create = true) }) {
                    Text("Create", fontSize = StandardFontSize)
                }
            }

            Column(
                Modifier
                    .padding(10.dp)
                    .navigationBarsPadding()
            ) {
                DataFolderSelectScreen(
                    name = storageName,
                    enabled = !loading && !busy,
                    onClear = { runAction { onClearDataFolder() } },
                    onFolderSelected = { uri -> runAction { onDataFolderSelected(uri) } }
                )

                HorizontalDivider(thickness = 3.dp)

                Column() {
                    Row() {
                        Text("COLD KEY ")
                        Text(coldKeyPreview ?: "", fontWeight = FontWeight.Bold)
                    }
                    Row(Modifier) {
                        if (coldKeyPreview != null) {
                            Button(
                                enabled = !busy && !loading,
                                onClick = {
                                    isColdKeyPromptScreenOpen = true
                                }, modifier = Modifier
                                    .padding(5.dp)
                                    .weight(1f)
                            ) {
                                Text("Update")
                            }
                            Button(
                                enabled = !busy && !loading,
                                onClick = {
                                    confirmDelete = true
                                }, modifier = Modifier
                                    .padding(5.dp)
                                    .weight(1f)
                            ) {
                                Text("Delete")
                            }
                        } else {
                            Button(
                                enabled = !busy && !loading,
                                onClick = {
                                    isColdKeyPromptScreenOpen = true
                                }, modifier = Modifier
                                    .padding(5.dp)
                                    .weight(1f)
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
            Surface { Text(message, Modifier.padding(16.dp)) }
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
                        ColdKeySecurity.generateMasterKey()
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

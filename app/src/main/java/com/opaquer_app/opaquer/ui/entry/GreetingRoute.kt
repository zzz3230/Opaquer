package com.opaquer_app.opaquer.ui.entry

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.fragment.app.FragmentActivity
import com.opaquer_app.opaquer.ColdKeySecurity
import com.opaquer_app.opaquer.EncryptedColdKey
import com.opaquer_app.opaquer.R
import com.opaquer_app.opaquer.model.ArchiveViewModel
import com.opaquer_app.opaquer.ui.theme.LargeFontSize
import com.opaquer_app.opaquer.ui.theme.OpaquerTheme
import com.opaquer_app.opaquer.ui.theme.StandardFontSize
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

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun Previewer() {
    OpaquerTheme {
        Box(Modifier.statusBarsPadding()) {
            GreetingScreen(
                { _, _ -> },
                {},
                ""
            )
        }
    }
}

@Composable
fun GreetingScreen(
    onOpenArchive: (CharArray, ByteArray) -> Unit,
    onCreateArchive: (CharArray) -> Unit,
    stats: String
){
    var isStatisticsDialogOpen by rememberSaveable { mutableStateOf(false) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .padding(10.dp)
            .verticalScroll(rememberScrollState())
    ) {

        Button(onClick = { isStatisticsDialogOpen = true },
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
            rememberTextFieldState(""),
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
            Text("Cold key is protected")
        }


        Button(onClick = {
            onOpenArchive("hello".toCharArray(), ByteArray(32))
        }) {
            Text("Open", fontSize = StandardFontSize)
        }

        OrDivider()

        Button(onClick = {
            onCreateArchive("hello".toCharArray())
        }) {
            Text("Init new crate", fontSize = StandardFontSize)
        }

        Button(onClick = {
        }) {
            Text("Open without", fontSize = StandardFontSize)
        }

        if (isStatisticsDialogOpen) {
            StatisticsScreen(
                { isStatisticsDialogOpen = false },
                stats
            )
        }


    }
}

@Composable
fun GreetingRoute(
    viewModel: ArchiveViewModel,
    onOpenArchiveScreen: () -> Unit
) {
    GreetingScreen(
        { password, coldKey ->
            viewModel.openArchive(password, coldKey)
            onOpenArchiveScreen()
        },
        { password ->
            viewModel.createArchive(password)
            onOpenArchiveScreen()
        },
        viewModel.storageSummary()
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
                        coldKey = coldKey,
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
                            status = if (coldKey.contentEquals(it)) {
                                "SUCCESS: Keys are identical"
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

        Text("Decrypted key:")
        Text(decrypted?.contentToString() ?: "null")

        HorizontalDivider()

        Text(status)
    }
}

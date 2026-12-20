package com.opaquer_app.opaquer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.opaquer_app.opaquer.model.ArchiveViewModel
import com.opaquer_app.opaquer.service.ArchiveService
import com.opaquer_app.opaquer.ui.entry.GreetingRoute
import com.opaquer_app.opaquer.storage.StoragePreferences
import com.opaquer_app.opaquer.ui.theme.OpaquerTheme

class MainActivity : FragmentActivity() {

    private val viewModel: ArchiveViewModel by viewModels {
        viewModelFactory {
            initializer {
                val context = applicationContext

                ArchiveViewModel(
                    onStartArchiveService = {
                        startForegroundService(
                            Intent(
                                context,
                                ArchiveService::class.java
                            )
                        )
                    },
                    onStopArchiveService = {
                        stopService(
                            Intent(
                                context,
                                ArchiveService::class.java
                            )
                        )
                    },
                    noBackupFilesDir = context.noBackupFilesDir,
                    storage = StoragePreferences(context),
                    contentResolver = context.contentResolver
                )
            }
        }
    }

    private fun logLifecycle(event: String) {
        Log.d("Lifecycle", "$event: activity=${hashCode()}, task=$taskId")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        logLifecycle("onCreate")

        if (savedInstanceState == null) handleIntent(intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                scrim = android.graphics.Color.TRANSPARENT,
                darkScrim = android.graphics.Color.TRANSPARENT
            )
        )
        setContent {
            OpaquerTheme {
                OpaquerApp(viewModel)
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    100
                )
            }
        }
    }

    override fun onRestart() {
        super.onRestart()
        logLifecycle("onRestart")
    }

    override fun onStart() {
        super.onStart()
        logLifecycle("onStart")
    }

    override fun onResume() {
        super.onResume()
        logLifecycle("onResume")
    }

    override fun onPause() {
        super.onPause()
        logLifecycle("onPause")
    }

    override fun onStop() {
        super.onStop()
        logLifecycle("onStop")
    }

    override fun onDestroy() {
        super.onDestroy()
        logLifecycle("onDestroy")
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        logLifecycle("onWindowFocusChanged($hasFocus)")
    }

    override fun onTopResumedActivityChanged(isTopResumedActivity: Boolean) {
        super.onTopResumedActivityChanged(isTopResumedActivity)
        logLifecycle("onTopResumedActivityChanged($isTopResumedActivity)")
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        logLifecycle("onNewIntent")
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent) {
        if (intent.action != Intent.ACTION_SEND && intent.action != Intent.ACTION_SEND_MULTIPLE) return
        val files = intent.sharedFilesOrNull()
        if (files == null) {
            Toast.makeText(this, "No supported files to import", Toast.LENGTH_SHORT).show()
            return
        }
        if (!viewModel.isArchiveOpen()) {
            Toast.makeText(this, "Open your archive to import shared files", Toast.LENGTH_SHORT).show()
        }
        viewModel.importSharedFiles(files)
    }
}


//
//@Preview(showBackground = true, showSystemUi = true)
//@Composable
//fun HomeRoute() {
//    var enterText by rememberSaveable() { mutableStateOf(0) }
//
//    Box(Modifier.statusBarsPadding()) {
//        GreetingRoute({})
//    }
//
//}

@Composable
fun OpaquerApp(viewModel: ArchiveViewModel) {

    Box(Modifier.statusBarsPadding()) {
        AppNavigation(viewModel)
    }

//    var currentDestination by rememberSaveable { mutableStateOf(AppDestinations.HOME) }
//
//    NavigationSuiteScaffold(
//        navigationSuiteItems = {
//            AppDestinations.entries.forEach {
//                item(
//                    icon = {
//                        Icon(
//                            painterResource(it.icon),
//                            contentDescription = it.label
//                        )
//                    },
//                    label = { Text(it.label) },
//                    selected = it == currentDestination,
//                    onClick = { currentDestination = it }
//                )
//            }
//        }
//    ) {
//        if (currentDestination == AppDestinations.PROFILE) {
//            HomeScreen()
//        } else {
//            Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
//
//            }
//        }
//    }
}

enum class AppDestinations(
    val label: String,
    val icon: Int,
) {
    HOME("Home", R.drawable.ic_home),
    FAVORITES("Favorites", R.drawable.ic_favorite),
    PROFILE("Profile", R.drawable.ic_account_box),
}

package com.opaquer_app.opaquer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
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
                    storage = StoragePreferences(context)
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

        handleIntent(intent)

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


        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent) {
        when (intent.action) {
            Intent.ACTION_SEND -> {

            }

            Intent.ACTION_SEND_MULTIPLE -> {

            }
        }
        debugIntent(intent)
    }

    @Suppress("DEPRECATION")
    fun debugIntent(intent: Intent) {
        Log.d("ShareDebug", "Action: ${intent.action}")
        Log.d("ShareDebug", "Type: ${intent.type}")
        Log.d("ShareDebug", "Data: ${intent.data}")
        Log.d("ShareDebug", "Flags: ${intent.flags}")
        Log.d("ShareDebug", "Categories: ${intent.categories}")
        Log.d("ShareDebug", "DataString: ${intent.dataString}")

        intent.extras?.let { extras ->
            for (key in extras.keySet()) {
                val value = extras.get(key)

                Log.d(
                    "ShareDebug",
                    "$key = $value (${value?.javaClass?.name})"
                )
            }
        }

        intent.clipData?.let { clip ->
            for (i in 0 until clip.itemCount) {
                val item = clip.getItemAt(i)

                Log.d("ShareDebug", "ClipData[$i]:")
                Log.d("ShareDebug", "  URI: ${item.uri}")
                Log.d("ShareDebug", "  Text: ${item.text}")
                Log.d("ShareDebug", "  HTML: ${item.htmlText}")
            }
        }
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

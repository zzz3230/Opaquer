package com.opaquer_app.opaquer

import android.os.Bundle
import androidx.activity.ComponentActivity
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
import com.opaquer_app.opaquer.model.ArchiveViewModel
import com.opaquer_app.opaquer.ui.entry.GreetingRoute
import com.opaquer_app.opaquer.ui.theme.OpaquerTheme

class MainActivity : FragmentActivity() {

    private val viewModel: ArchiveViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OpaquerTheme {
                OpaquerApp(viewModel)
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

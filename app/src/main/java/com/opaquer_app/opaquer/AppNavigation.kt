package com.opaquer_app.opaquer

import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.opaquer_app.opaquer.ui.workspace.EntryDecisionDialog
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.opaquer_app.opaquer.model.ArchiveViewModel
import com.opaquer_app.opaquer.ui.entry.GreetingRoute
import com.opaquer_app.opaquer.ui.workspace.BrowserRoute
import com.opaquer_app.opaquer.ui.workspace.FileViewRoute


@Composable
fun AppNavigation(viewModel: ArchiveViewModel) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Screen.Greeting
    ) {
        composable<Screen.Greeting> {
            GreetingRoute(
                viewModel,
                onOpenArchiveScreen = { navController.navigate(Screen.ArchiveBrowser) }
            )
        }

        composable<Screen.ArchiveBrowser> {
            BrowserRoute(
                viewModel,
                onBack = { navController.popBackStack() },
                onOpenFile = { filePath ->
                    navController.navigate(Screen.FileViewScreen(filePath))
                }
            )
        }

        composable<Screen.FileViewScreen> {
            val args = it.toRoute<Screen.FileViewScreen>()
            FileViewRoute(viewModel, args.filePath) { navController.popBackStack() }
        }
    }
    viewModel.entryPrompt.collectAsStateWithLifecycle()
        .value?.let {
            EntryDecisionDialog(it)
        }
}

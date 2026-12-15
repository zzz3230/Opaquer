package com.opaquer_app.opaquer

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.opaquer_app.opaquer.model.ArchiveViewModel
import com.opaquer_app.opaquer.ui.entry.GreetingRoute
import com.opaquer_app.opaquer.ui.workspace.BrowserRoute
import com.opaquer_app.opaquer.ui.workspace.ImageViewRoute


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
                onOpenImageViewScreen = { filePath ->
                    navController.navigate(Screen.ImageViewScreen(filePath))
                    println("navigate to ImageViewScreen($filePath) from BrowserScreen")
                }
            )
        }

        composable<Screen.ImageViewScreen> {
            val args = it.toRoute<Screen.ImageViewScreen>()
            ImageViewRoute(viewModel, args.filePath)
        }
    }
}
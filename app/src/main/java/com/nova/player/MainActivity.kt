package com.nova.player

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.nova.player.data.SettingsRepo
import com.nova.player.ui.LibraryScreen
import com.nova.player.ui.NetworkScreen
import com.nova.player.ui.PlayerScreen
import com.nova.player.ui.SettingsScreen
import com.nova.player.ui.theme.NovaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: PlayerViewModel by viewModels()

            NovaTheme {
                val navController = rememberNavController()

                NavHost(
                    navController = navController,
                    startDestination = "library"
                ) {
                    composable("library") {
                        LibraryScreen(
                            navController = navController,
                            viewModel = viewModel
                        )
                    }

                    composable(
                        route = "player/{mediaId}",
                        arguments = listOf(
                            navArgument("mediaId") { type = NavType.StringType }
                        )
                    ) { backStackEntry ->
                        val mediaId = backStackEntry.arguments?.getString("mediaId") ?: ""
                        PlayerScreen(
                            mediaId = mediaId,
                            viewModel = viewModel,
                            onNavigateBack = {
                                if (viewModel.isPlaying) {
                                    viewModel.pausePlayback()
                                }
                                navController.popBackStack()
                            }
                        )
                    }

                    composable("settings") {
                        SettingsScreen(
                            viewModel = viewModel,
                            navigateToPlayer = { mediaId ->
                                navController.navigate("player/$mediaId")
                            }
                        )
                    }

                    composable("network") {
                        NetworkScreen(
                            navController = navController,
                            viewModel = viewModel
                        )
                    }
                }
            }
        }

        // Load settings during activity creation
        SettingsRepo.initialize(applicationContext)
    }
}

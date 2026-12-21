package com.tiendakids.studiocam

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.tiendakids.studiocam.ui.StudioViewModel
import com.tiendakids.studiocam.ui.camera.CameraScreen
import com.tiendakids.studiocam.ui.camera.CameraScreenCallbacks
import com.tiendakids.studiocam.ui.editor.EditorScreen
import com.tiendakids.studiocam.ui.settings.StoreSettingsScreen
import com.tiendakids.studiocam.ui.theme.StudioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            StudioTheme {
                val navController = rememberNavController()
                val studioViewModel: StudioViewModel = viewModel()

                NavHost(navController = navController, startDestination = Routes.CAMERA) {
                    composable(Routes.CAMERA) {
                        CameraScreen(
                            callbacks = CameraScreenCallbacks(
                                onPhotoReady = { bitmap ->
                                    studioViewModel.processCapturedPhoto(bitmap)
                                    navController.navigate(Routes.EDITOR)
                                },
                                onOpenSettings = {
                                    navController.navigate(Routes.SETTINGS)
                                },
                            ),
                        )
                    }
                    composable(Routes.EDITOR) {
                        EditorScreen(
                            viewModel = studioViewModel,
                            onBackToCamera = { navController.popBackStack() },
                        )
                    }
                    composable(Routes.SETTINGS) {
                        StoreSettingsScreen(
                            viewModel = studioViewModel,
                            onBack = { navController.popBackStack() },
                        )
                    }
                }
            }
        }
    }
}

private object Routes {
    const val CAMERA = "camera"
    const val EDITOR = "editor"
    const val SETTINGS = "settings"
}

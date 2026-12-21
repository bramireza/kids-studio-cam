package com.tiendakids.studiocam

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.tiendakids.studiocam.domain.model.PresetCatalog
import com.tiendakids.studiocam.ui.StudioViewModel
import com.tiendakids.studiocam.ui.camera.CameraScreen
import com.tiendakids.studiocam.ui.camera.CameraScreenCallbacks
import com.tiendakids.studiocam.ui.editor.EditorCallbacks
import com.tiendakids.studiocam.ui.editor.EditorScreen
import com.tiendakids.studiocam.ui.gallery.GalleryCallbacks
import com.tiendakids.studiocam.ui.gallery.PresetsGalleryScreen
import com.tiendakids.studiocam.ui.settings.StoreSettingsScreen
import com.tiendakids.studiocam.ui.theme.StudioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            StudioTheme {
                val navController = rememberNavController()
                val studioViewModel: StudioViewModel = viewModel()
                val selectedPreset by studioViewModel.selectedPreset.collectAsState()

                NavHost(navController = navController, startDestination = Routes.GALLERY) {
                    composable(Routes.GALLERY) {
                        PresetsGalleryScreen(
                            viewModel = studioViewModel,
                            callbacks = GalleryCallbacks(
                                onOpenCamera = { navController.navigate(Routes.CAMERA) },
                                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                                onPhotoPicked = { bitmap ->
                                    studioViewModel.processCapturedPhoto(bitmap)
                                    navController.navigate(Routes.EDITOR)
                                },
                            ),
                        )
                    }
                    composable(Routes.CAMERA) {
                        CameraScreen(
                            callbacks = CameraScreenCallbacks(
                                activePresetName = PresetCatalog.byId(selectedPreset).displayName,
                                onPhotoReady = { bitmap ->
                                    studioViewModel.processCapturedPhoto(bitmap)
                                    navController.navigate(Routes.EDITOR)
                                },
                                onBackToStyles = { navController.popBackStack() },
                            ),
                        )
                    }
                    composable(Routes.EDITOR) {
                        EditorScreen(
                            viewModel = studioViewModel,
                            callbacks = EditorCallbacks(
                                onBackToCamera = { navController.popBackStack() },
                                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                            ),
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
    const val GALLERY = "gallery"
    const val CAMERA = "camera"
    const val EDITOR = "editor"
    const val SETTINGS = "settings"
}

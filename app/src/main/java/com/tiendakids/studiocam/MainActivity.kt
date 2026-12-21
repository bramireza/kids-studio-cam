package com.tiendakids.studiocam

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.tiendakids.studiocam.domain.model.PresetCatalog
import com.tiendakids.studiocam.ui.StudioViewModel
import com.tiendakids.studiocam.ui.about.AboutAppDialog
import com.tiendakids.studiocam.ui.about.StartupUpdateDialog
import com.tiendakids.studiocam.ui.camera.CameraScreen
import com.tiendakids.studiocam.ui.camera.CameraScreenCallbacks
import com.tiendakids.studiocam.ui.editor.EditorCallbacks
import com.tiendakids.studiocam.ui.editor.EditorScreen
import com.tiendakids.studiocam.ui.gallery.GalleryCallbacks
import com.tiendakids.studiocam.ui.gallery.PresetsGalleryScreen
import com.tiendakids.studiocam.ui.saved.SavedPhotosCallbacks
import com.tiendakids.studiocam.ui.saved.SavedPhotosScreen
import com.tiendakids.studiocam.ui.settings.SettingsCallbacks
import com.tiendakids.studiocam.ui.settings.StoreSettingsScreen
import com.tiendakids.studiocam.ui.theme.StudioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            StudioTheme {
                val navController = rememberNavController()
                val studioViewModel: StudioViewModel = viewModel()
                val selectedPreset by studioViewModel.selectedPreset.collectAsState()
                val updateState by studioViewModel.updateState.collectAsState()
                val startupPopup by studioViewModel.startupUpdatePopup.collectAsState()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route
                val context = LocalContext.current
                var showAboutDialog by remember { mutableStateOf(false) }

                val showBottomBar = currentRoute in setOf(Routes.GALLERY, Routes.SAVED, Routes.SETTINGS)

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = {
                        if (!showBottomBar) return@Scaffold
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            NavigationBarItem(
                                selected = currentRoute == Routes.GALLERY,
                                onClick = {
                                    navController.navigate(Routes.GALLERY) {
                                        popUpTo(Routes.GALLERY) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                },
                                icon = { Icon(Icons.Default.GridView, contentDescription = null) },
                                label = { Text(stringResource(R.string.nav_styles), fontWeight = FontWeight.SemiBold) },
                            )
                            NavigationBarItem(
                                selected = currentRoute == Routes.SAVED,
                                onClick = {
                                    navController.navigate(Routes.SAVED) {
                                        popUpTo(Routes.GALLERY)
                                        launchSingleTop = true
                                    }
                                },
                                icon = { Icon(Icons.Default.PhotoLibrary, contentDescription = null) },
                                label = { Text(stringResource(R.string.nav_my_photos), fontWeight = FontWeight.SemiBold) },
                            )
                            NavigationBarItem(
                                selected = currentRoute == Routes.SETTINGS,
                                onClick = {
                                    navController.navigate(Routes.SETTINGS) {
                                        popUpTo(Routes.GALLERY)
                                        launchSingleTop = true
                                    }
                                },
                                icon = { Icon(Icons.Default.Storefront, contentDescription = null) },
                                label = { Text(stringResource(R.string.nav_store), fontWeight = FontWeight.SemiBold) },
                            )
                        }
                    },
                ) { outerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = Routes.GALLERY,
                        modifier = Modifier.padding(outerPadding),
                    ) {
                        composable(Routes.GALLERY) {
                            PresetsGalleryScreen(
                                viewModel = studioViewModel,
                                callbacks = GalleryCallbacks(
                                    onOpenCamera = { navController.navigate(Routes.CAMERA) },
                                    onOpenSettings = {
                                        navController.navigate(Routes.SETTINGS) { launchSingleTop = true }
                                    },
                                    onPhotoPicked = { bitmap ->
                                        studioViewModel.processCapturedPhoto(bitmap)
                                        navController.navigate(Routes.EDITOR)
                                    },
                                    onOpenAbout = { showAboutDialog = true },
                                ),
                            )
                        }
                        composable(Routes.SAVED) {
                            SavedPhotosScreen(
                                viewModel = studioViewModel,
                                callbacks = SavedPhotosCallbacks(
                                    onOpenEditor = { navController.navigate(Routes.EDITOR) },
                                    onGoToStyles = {
                                        navController.navigate(Routes.GALLERY) {
                                            popUpTo(Routes.GALLERY) { inclusive = true }
                                        }
                                    },
                                    onOpenAbout = { showAboutDialog = true },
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
                                    onBack = { navController.popBackStack() },
                                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                                ),
                            )
                        }
                        composable(Routes.SETTINGS) {
                            StoreSettingsScreen(
                                viewModel = studioViewModel,
                                callbacks = SettingsCallbacks(
                                    onBack = {
                                        if (!navController.popBackStack()) {
                                            navController.navigate(Routes.GALLERY)
                                        }
                                    },
                                    onOpenAbout = { showAboutDialog = true },
                                ),
                            )
                        }
                    }
                }

                val pendingRelease = startupPopup
                if (pendingRelease != null) {
                    StartupUpdateDialog(
                        release = pendingRelease,
                        onUpdateNow = {
                            studioViewModel.downloadAndInstallUpdate(pendingRelease) { intent ->
                                context.startActivity(intent)
                            }
                        },
                        onLater = { studioViewModel.dismissStartupUpdatePopup() },
                    )
                }

                if (showAboutDialog) {
                    AboutAppDialog(
                        updateState = updateState,
                        onCheckUpdates = { studioViewModel.checkForUpdates(isStartup = false) },
                        onInstallUpdate = { release ->
                            showAboutDialog = false
                            studioViewModel.downloadAndInstallUpdate(release) { intent ->
                                context.startActivity(intent)
                            }
                        },
                        onDismiss = { showAboutDialog = false },
                    )
                }
            }
        }
    }
}

private object Routes {
    const val GALLERY = "gallery"
    const val SAVED = "saved"
    const val CAMERA = "camera"
    const val EDITOR = "editor"
    const val SETTINGS = "settings"
}

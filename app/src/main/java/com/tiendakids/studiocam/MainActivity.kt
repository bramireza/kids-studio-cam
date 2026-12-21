package com.tiendakids.studiocam

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.tiendakids.studiocam.ui.theme.LocalStudioColors
import com.tiendakids.studiocam.ui.theme.StudioTheme

private data class FloatingDockItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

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

                val showFloatingDock = currentRoute in setOf(Routes.GALLERY, Routes.SAVED, Routes.SETTINGS)

                Surface(
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        NavHost(
                            navController = navController,
                            startDestination = Routes.GALLERY,
                            modifier = Modifier.fillMaxSize(),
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

                        if (showFloatingDock) {
                            FloatingPillDock(
                                currentRoute = currentRoute,
                                onSelectRoute = { target ->
                                    navController.navigate(target) {
                                        popUpTo(Routes.GALLERY) { inclusive = (target == Routes.GALLERY) }
                                        launchSingleTop = true
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(horizontal = 24.dp, vertical = 12.dp),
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

@Composable
private fun FloatingPillDock(
    currentRoute: String?,
    onSelectRoute: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val studioColors = LocalStudioColors.current
    val items = listOf(
        FloatingDockItem(Routes.GALLERY, stringResource(R.string.nav_styles), Icons.Rounded.AutoAwesome),
        FloatingDockItem(Routes.SAVED, stringResource(R.string.nav_my_photos), Icons.Rounded.PhotoLibrary),
        FloatingDockItem(Routes.SETTINGS, stringResource(R.string.nav_store), Icons.Rounded.Storefront),
    )

    Surface(
        color = studioColors.dockBackground,
        shape = RoundedCornerShape(32.dp),
        shadowElevation = 14.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { item ->
                val selected = currentRoute == item.route
                Surface(
                    color = if (selected) studioColors.dockActivePill else androidx.compose.ui.graphics.Color.Transparent,
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .clickable { onSelectRoute(item.route) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val contentColor = if (selected) {
                            studioColors.dockActiveContent
                        } else {
                            studioColors.dockInactiveContent
                        }
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = item.label,
                            color = contentColor,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                            maxLines = 1,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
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

package com.tiendakids.studiocam.ui.gallery

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.integerResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tiendakids.studiocam.R
import com.tiendakids.studiocam.imaging.GalleryBitmapLoader
import kotlinx.coroutines.launch
import com.tiendakids.studiocam.domain.model.PresetCatalog
import com.tiendakids.studiocam.domain.model.PresetCategory
import com.tiendakids.studiocam.domain.model.PresetDefinition
import com.tiendakids.studiocam.ui.StudioViewModel
import com.tiendakids.studiocam.ui.about.TopBarUpdateAndInfoActions
import com.tiendakids.studiocam.ui.about.TopBarUpdateCallbacks
import com.tiendakids.studiocam.ui.theme.LocalStudioColors

data class GalleryCallbacks(
    val onOpenCamera: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onPhotoPicked: (Bitmap) -> Unit,
    val onOpenAbout: () -> Unit,
)

private data class PresetPreviewCardModel(
    val preset: PresetDefinition,
    val preview: Bitmap?,
    val selected: Boolean,
    val onSelect: () -> Unit,
)

@Composable
fun PresetsGalleryScreen(
    viewModel: StudioViewModel,
    callbacks: GalleryCallbacks,
) {
    val storeConfig by viewModel.storeConfig.collectAsState()
    val selectedPresetId by viewModel.selectedPreset.collectAsState()
    val previews by viewModel.galleryPreviews.collectAsState()
    val updateState by viewModel.updateState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val studioColors = LocalStudioColors.current

    var activeFilter by remember { mutableStateOf<PresetCategory?>(null) }
    val filteredPresets = remember(activeFilter) { PresetCatalog.byCategory(activeFilter) }

    val galleryPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            GalleryBitmapLoader.loadUpright(context, uri)?.let(callbacks.onPhotoPicked)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val columns = integerResource(R.integer.preset_grid_columns)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 12.dp, top = 4.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.gallery_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(20.dp),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(onClick = callbacks.onOpenSettings),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = storeConfig.storeName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = studioColors.accentCoral,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    TopBarUpdateAndInfoActions(
                        callbacks = TopBarUpdateCallbacks(
                            updateState = updateState,
                            onInstallUpdate = { release ->
                                viewModel.downloadAndInstallUpdate(release) { intent ->
                                    context.startActivity(intent)
                                }
                            },
                            onRetryCheck = { viewModel.checkForUpdates(isStartup = false) },
                            onOpenAbout = callbacks.onOpenAbout,
                        ),
                    )
                }
            }

            // Category filter pills (Todos | Coloridos | Boutique | Navidad | Año Nuevo)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CategoryPill(
                    label = stringResource(R.string.gallery_filter_all),
                    selected = activeFilter == null,
                    onClick = { activeFilter = null },
                )
                CategoryPill(
                    label = stringResource(R.string.gallery_filter_colorful),
                    selected = activeFilter == PresetCategory.COLORFUL,
                    onClick = { activeFilter = PresetCategory.COLORFUL },
                )
                CategoryPill(
                    label = stringResource(R.string.gallery_filter_boutique),
                    selected = activeFilter == PresetCategory.BOUTIQUE,
                    onClick = { activeFilter = PresetCategory.BOUTIQUE },
                )
                CategoryPill(
                    label = stringResource(R.string.gallery_filter_christmas),
                    selected = activeFilter == PresetCategory.CHRISTMAS,
                    onClick = { activeFilter = PresetCategory.CHRISTMAS },
                )
                CategoryPill(
                    label = stringResource(R.string.gallery_filter_new_year),
                    selected = activeFilter == PresetCategory.NEW_YEAR,
                    onClick = { activeFilter = PresetCategory.NEW_YEAR },
                )
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 94.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(filteredPresets, key = { it.id.name }) { preset ->
                    PresetPreviewCard(
                        model = PresetPreviewCardModel(
                            preset = preset,
                            preview = previews[preset.id],
                            selected = selectedPresetId == preset.id,
                            onSelect = { viewModel.selectPresetForCapture(preset.id) },
                        ),
                    )
                }
            }
        }

        // Clean floating Camera + Gallery bar right above bottom nav
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = CircleShape,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .clickable { galleryPicker.launch("image/*") },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = stringResource(R.string.gallery_cta_pick),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Button(
                onClick = callbacks.onOpenCamera,
                shape = RoundedCornerShape(28.dp),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = studioColors.accentCoral,
                    contentColor = Color.White,
                ),
                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(22.dp))
                Text(
                    text = stringResource(R.string.gallery_cta_camera),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun CategoryPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val studioColors = LocalStudioColors.current
    Surface(
        color = if (selected) studioColors.actionPrimary else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        shadowElevation = if (selected) 4.dp else 1.dp,
        modifier = Modifier
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
        ) {
            Text(
                text = label,
                color = if (selected) studioColors.onActionPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PresetPreviewCard(
    model: PresetPreviewCardModel,
) {
    val studioColors = LocalStudioColors.current
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = if (model.selected) 8.dp else 3.dp,
        border = if (model.selected) BorderStroke(3.dp, studioColors.accentCoral) else null,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = model.onSelect),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(studioColors.skeletonBase),
        ) {
            if (model.preview != null) {
                Image(
                    bitmap = model.preview.asImageBitmap(),
                    contentDescription = model.preset.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Surface(
                color = Color(0xCC14151D),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp),
            ) {
                Text(
                    text = model.preset.displayName,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }

            if (model.selected) {
                Surface(
                    color = studioColors.accentCoral,
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .size(28.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = stringResource(R.string.gallery_selected_badge),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

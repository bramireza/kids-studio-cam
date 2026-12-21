package com.tiendakids.studiocam.ui.saved

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.integerResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tiendakids.studiocam.R
import com.tiendakids.studiocam.domain.model.PresetCatalog
import com.tiendakids.studiocam.domain.model.PriceFormatter
import com.tiendakids.studiocam.domain.model.SavedPhotoProject
import com.tiendakids.studiocam.ui.StudioViewModel
import com.tiendakids.studiocam.ui.about.TopBarUpdateAndInfoActions
import com.tiendakids.studiocam.ui.about.TopBarUpdateCallbacks
import com.tiendakids.studiocam.ui.components.LargeFontPolicy
import com.tiendakids.studiocam.ui.components.SeniorActionDialog
import com.tiendakids.studiocam.ui.components.SeniorActionTone
import com.tiendakids.studiocam.ui.components.SeniorDialogAction
import com.tiendakids.studiocam.ui.theme.LocalStudioColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SavedPhotosCallbacks(
    val onOpenEditor: () -> Unit,
    val onGoToStyles: () -> Unit,
    val onOpenAbout: () -> Unit,
)

@Composable
fun SavedPhotosScreen(
    viewModel: StudioViewModel,
    callbacks: SavedPhotosCallbacks,
) {
    val projects by viewModel.savedProjects.collectAsState()
    val updateState by viewModel.updateState.collectAsState()
    val context = LocalContext.current
    var pendingDelete by remember { mutableStateOf<SavedPhotoProject?>(null) }
    var previewingProject by remember { mutableStateOf<SavedPhotoProject?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.saved_title),
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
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

        if (projects.isEmpty()) {
            EmptySavedState(
                onGoToStyles = callbacks.onGoToStyles,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val columns = integerResource(R.integer.preset_grid_columns)
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(projects, key = { it.id }) { project ->
                    SavedProjectCard(
                        project = project,
                        onPreview = { previewingProject = project },
                        onShare = { context.startActivity(viewModel.buildShareIntentForProject(project)) },
                        onEdit = { viewModel.openSavedProjectForEdit(project, onLoaded = callbacks.onOpenEditor) },
                        onDelete = { pendingDelete = project },
                    )
                }
            }
        }
    }

    val lightbox = previewingProject
    if (lightbox != null) {
        PhotoLightboxDialog(
            project = lightbox,
            onShare = { context.startActivity(viewModel.buildShareIntentForProject(lightbox)) },
            onEdit = {
                previewingProject = null
                viewModel.openSavedProjectForEdit(lightbox, onLoaded = callbacks.onOpenEditor)
            },
            onDismiss = { previewingProject = null },
        )
    }

    val toDelete = pendingDelete
    if (toDelete != null) {
        SeniorActionDialog(
            title = stringResource(R.string.saved_delete_confirm_title),
            body = stringResource(R.string.saved_delete_confirm_body),
            onDismiss = { pendingDelete = null },
            actions = listOf(
                SeniorDialogAction(
                    label = stringResource(R.string.saved_delete_confirm_yes),
                    tone = SeniorActionTone.DESTRUCTIVE,
                    onClick = {
                        viewModel.deleteSavedProject(toDelete.id)
                        pendingDelete = null
                    },
                ),
                SeniorDialogAction(
                    label = stringResource(R.string.saved_delete_confirm_no),
                    tone = SeniorActionTone.NEUTRAL,
                    onClick = { pendingDelete = null },
                ),
            ),
        )
    }
}

@Composable
private fun PhotoLightboxDialog(
    project: SavedPhotoProject,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val studioColors = LocalStudioColors.current
    val fullBmp by produceState<Bitmap?>(initialValue = null, project.renderedPath, project.createdAtMillis) {
        value = withContext(Dispatchers.IO) {
            BitmapFactory.decodeFile(project.renderedPath)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = PresetCatalog.byId(project.metadata.preset).displayName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.saved_btn_close),
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(studioColors.canvasStage),
                    contentAlignment = Alignment.Center,
                ) {
                    val bmp = fullBmp
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = stringResource(R.string.editor_preview_cd),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                Button(
                    onClick = onShare,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = studioColors.whatsappGreen,
                        contentColor = Color.White,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null)
                    Text(
                        text = stringResource(R.string.saved_sheet_whatsapp),
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }

                Button(
                    onClick = onEdit,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = studioColors.softInputFill,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null)
                    Text(
                        text = stringResource(R.string.saved_btn_edit),
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedProjectCard(
    project: SavedPhotoProject,
    onPreview: () -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val studioColors = LocalStudioColors.current
    val showIcons = LargeFontPolicy.shouldShowCompactButtonIcon(LocalConfiguration.current.fontScale)
    val thumb by produceState<Bitmap?>(initialValue = null, key1 = project.renderedPath, key2 = project.createdAtMillis) {
        value = withContext(Dispatchers.IO) {
            val opts = BitmapFactory.Options().apply { inSampleSize = 3 }
            BitmapFactory.decodeFile(project.renderedPath, opts)
        }
    }
    val presetName = PresetCatalog.byId(project.metadata.preset).displayName
    val price = PriceFormatter.resolve(project.metadata.regularPrice, project.metadata.offerPrice)
    val infoLine = listOfNotNull(
        project.metadata.sizeRange.takeIf { it.isNotBlank() },
        price.mainPrice,
    ).joinToString(" • ")

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 4.dp,
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(studioColors.skeletonBase)
                    .clickable(onClick = onPreview),
                contentAlignment = Alignment.Center,
            ) {
                val bmp = thumb
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = presetName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .background(Color(0xB314151D), CircleShape)
                        .size(40.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = stringResource(R.string.saved_btn_delete),
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = presetName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (infoLine.isNotEmpty()) {
                    Text(
                        text = infoLine,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Button(
                    onClick = onShare,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = studioColors.whatsappGreen,
                        contentColor = studioColors.onWhatsappGreen,
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                ) {
                    if (showIcons) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Text(
                        text = stringResource(R.string.saved_btn_share),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = if (showIcons) 5.dp else 0.dp),
                    )
                }

                Button(
                    onClick = onEdit,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = studioColors.softInputFill,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
                ) {
                    if (showIcons) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Text(
                        text = stringResource(R.string.saved_btn_edit),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = if (showIcons) 5.dp else 0.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptySavedState(
    onGoToStyles: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val studioColors = LocalStudioColors.current
    Column(
        modifier = modifier.padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = CircleShape,
            shadowElevation = 4.dp,
            modifier = Modifier.size(80.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = null,
                    tint = studioColors.accentCoral,
                    modifier = Modifier.size(36.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = stringResource(R.string.saved_empty_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.saved_empty_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(22.dp))
        Button(
            onClick = onGoToStyles,
            shape = RoundedCornerShape(26.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = studioColors.accentCoral,
                contentColor = Color.White,
            ),
            modifier = Modifier.heightIn(min = 52.dp),
        ) {
            Text(stringResource(R.string.nav_styles), style = MaterialTheme.typography.labelLarge)
        }
    }
}

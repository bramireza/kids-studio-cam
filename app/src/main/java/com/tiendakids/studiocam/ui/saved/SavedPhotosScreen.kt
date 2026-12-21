package com.tiendakids.studiocam.ui.saved

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.integerResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tiendakids.studiocam.R
import com.tiendakids.studiocam.domain.model.PresetCatalog
import com.tiendakids.studiocam.domain.model.PriceFormatter
import com.tiendakids.studiocam.domain.model.SavedPhotoProject
import com.tiendakids.studiocam.ui.StudioViewModel
import com.tiendakids.studiocam.ui.about.TopBarUpdateAndInfoActions
import com.tiendakids.studiocam.ui.about.TopBarUpdateCallbacks
import com.tiendakids.studiocam.ui.theme.LocalStudioColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SavedPhotosCallbacks(
    val onOpenEditor: () -> Unit,
    val onGoToStyles: () -> Unit,
    val onOpenAbout: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedPhotosScreen(
    viewModel: StudioViewModel,
    callbacks: SavedPhotosCallbacks,
) {
    val projects by viewModel.savedProjects.collectAsState()
    val updateState by viewModel.updateState.collectAsState()
    val context = LocalContext.current
    var pendingDelete by remember { mutableStateOf<SavedPhotoProject?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                title = {
                    Text(
                        text = stringResource(R.string.saved_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                actions = {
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
                },
            )
        },
    ) { padding ->
        if (projects.isEmpty()) {
            EmptySavedState(
                onGoToStyles = callbacks.onGoToStyles,
                modifier = Modifier.fillMaxSize().padding(padding),
            )
            return@Scaffold
        }

        val columns = integerResource(R.integer.preset_grid_columns)
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            items(projects, key = { it.id }) { project ->
                SavedProjectCard(
                    project = project,
                    onShare = { context.startActivity(viewModel.buildShareIntentForProject(project)) },
                    onEdit = { viewModel.openSavedProjectForEdit(project, onLoaded = callbacks.onOpenEditor) },
                    onDelete = { pendingDelete = project },
                )
            }
        }
    }

    val toDelete = pendingDelete
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.saved_delete_confirm_title)) },
            text = { Text(stringResource(R.string.saved_delete_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteSavedProject(toDelete.id)
                        pendingDelete = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.saved_delete_confirm_yes), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDelete = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.saved_delete_confirm_no))
                }
            },
        )
    }
}

@Composable
private fun SavedProjectCard(
    project: SavedPhotoProject,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val studioColors = LocalStudioColors.current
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
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, studioColors.hairlineBorder),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(studioColors.skeletonBase),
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
                        .padding(6.dp)
                        .background(Color(0xB326211D), RoundedCornerShape(12.dp))
                        .size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = stringResource(R.string.saved_btn_delete),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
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
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = studioColors.actionGreen,
                        contentColor = studioColors.onActionGreen,
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(
                        text = stringResource(R.string.saved_btn_share),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }

                OutlinedButton(
                    onClick = onEdit,
                    shape = MaterialTheme.shapes.medium,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(
                        text = stringResource(R.string.saved_btn_edit),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(start = 6.dp),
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
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Default.PhotoLibrary,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp),
        )
        Spacer(modifier = Modifier.height(14.dp))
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
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onGoToStyles,
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(
                containerColor = studioColors.actionGreen,
                contentColor = studioColors.onActionGreen,
            ),
            modifier = Modifier.heightIn(min = 52.dp),
        ) {
            Text(stringResource(R.string.nav_styles), style = MaterialTheme.typography.labelLarge)
        }
    }
}

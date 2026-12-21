package com.tiendakids.studiocam.ui.saved

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreHoriz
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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tiendakids.studiocam.R
import com.tiendakids.studiocam.domain.model.FolderCatalogRules
import com.tiendakids.studiocam.domain.model.FolderFilter
import com.tiendakids.studiocam.domain.model.PhotoFolder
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

private data class SavedCardActionCallbacks(
    val onPreview: () -> Unit,
    val onLongPress: () -> Unit,
    val onToggleSelect: () -> Unit,
    val onShare: () -> Unit,
    val onEdit: () -> Unit,
    val onMove: () -> Unit,
    val onDelete: () -> Unit,
)

@Composable
fun SavedPhotosScreen(
    viewModel: StudioViewModel,
    callbacks: SavedPhotosCallbacks,
) {
    val allProjects by viewModel.savedProjects.collectAsState()
    val folders by viewModel.folders.collectAsState()
    val activeFilter by viewModel.activeFolderFilter.collectAsState()
    val updateState by viewModel.updateState.collectAsState()
    val context = LocalContext.current

    val folderMap = remember(folders) { folders.associateBy { it.id } }
    val folderCounts = remember(allProjects) { FolderCatalogRules.countByFolder(allProjects) }
    val visibleProjects = remember(allProjects, activeFilter) {
        FolderCatalogRules.filterProjects(allProjects, activeFilter)
    }
    val activeFolder: PhotoFolder? = (activeFilter as? FolderFilter.Specific)?.let { folderMap[it.folderId] }

    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }
    var pendingDelete by remember { mutableStateOf<SavedPhotoProject?>(null) }
    var previewingProject by remember { mutableStateOf<SavedPhotoProject?>(null) }
    var movingProjectIds by remember { mutableStateOf<Set<String>?>(null) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var pendingMoveAfterCreate by remember { mutableStateOf<Set<String>?>(null) }
    var optionsFolder by remember { mutableStateOf<PhotoFolder?>(null) }
    var renamingFolder by remember { mutableStateOf<PhotoFolder?>(null) }
    var deletingFolder by remember { mutableStateOf<PhotoFolder?>(null) }

    val exitSelection = {
        selectionMode = false
        selectedIds = emptySet()
    }

    BackHandler(enabled = selectionMode) { exitSelection() }

    val shareBatch: (List<SavedPhotoProject>, String?) -> Unit = { batch, folderLabel ->
        if (batch.size > FolderCatalogRules.MAX_SHARE_BATCH) {
            Toast.makeText(
                context,
                context.getString(R.string.folder_batch_cap_toast, FolderCatalogRules.MAX_SHARE_BATCH),
                Toast.LENGTH_LONG,
            ).show()
        }
        viewModel.buildShareIntentForProjects(batch, folderLabel)?.let { context.startActivity(it) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        SavedPhotosHeader(
            selectionMode = selectionMode,
            selectedCount = selectedIds.size,
            onExitSelection = exitSelection,
            updateState = updateState,
            onInstallUpdate = { release ->
                viewModel.downloadAndInstallUpdate(release) { context.startActivity(it) }
            },
            onRetryUpdate = { viewModel.checkForUpdates(isStartup = false) },
            onOpenAbout = callbacks.onOpenAbout,
        )

        if (!selectionMode) {
            FolderChipStrip(
                totalCount = allProjects.size,
                unfiledCount = folderCounts[null] ?: 0,
                folders = folders,
                folderCounts = folderCounts,
                activeFilter = activeFilter,
                onSelectFilter = { filter ->
                    viewModel.selectFolderFilter(filter)
                    exitSelection()
                },
                onCreateNew = { showCreateFolderDialog = true },
            )

            FolderToolbarStrip(
                activeFolder = activeFolder,
                visibleCount = visibleProjects.size,
                onShareFolder = { shareBatch(visibleProjects, activeFolder?.name) },
                onStartSelection = {
                    selectionMode = true
                    selectedIds = emptySet()
                },
                onOpenFolderOptions = { activeFolder?.let { optionsFolder = it } },
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                allProjects.isEmpty() -> EmptySavedState(
                    title = stringResource(R.string.saved_empty_title),
                    body = stringResource(R.string.saved_empty_body),
                    showStylesCta = true,
                    onGoToStyles = callbacks.onGoToStyles,
                    modifier = Modifier.fillMaxSize(),
                )
                visibleProjects.isEmpty() -> EmptySavedState(
                    title = stringResource(R.string.folder_empty_title),
                    body = stringResource(R.string.folder_empty_body),
                    showStylesCta = false,
                    onGoToStyles = callbacks.onGoToStyles,
                    modifier = Modifier.fillMaxSize(),
                )
                else -> {
                    val columns = integerResource(R.integer.preset_grid_columns)
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(visibleProjects, key = { it.id }) { project ->
                            val isSelected = project.id in selectedIds
                            val badgeFolder = if (activeFilter == FolderFilter.All) {
                                project.folderId?.let { folderMap[it]?.name }
                            } else {
                                null
                            }
                            SavedProjectCard(
                                project = project,
                                folderLabel = badgeFolder,
                                selectionMode = selectionMode,
                                selected = isSelected,
                                actions = SavedCardActionCallbacks(
                                    onPreview = { previewingProject = project },
                                    onLongPress = {
                                        selectionMode = true
                                        selectedIds = selectedIds + project.id
                                    },
                                    onToggleSelect = {
                                        selectedIds = if (isSelected) {
                                            selectedIds - project.id
                                        } else {
                                            selectedIds + project.id
                                        }
                                    },
                                    onShare = {
                                        context.startActivity(viewModel.buildShareIntentForProject(project))
                                    },
                                    onEdit = {
                                        viewModel.openSavedProjectForEdit(project, onLoaded = callbacks.onOpenEditor)
                                    },
                                    onMove = { movingProjectIds = setOf(project.id) },
                                    onDelete = { pendingDelete = project },
                                ),
                            )
                        }
                    }
                }
            }
        }

        if (selectionMode) {
            val selectedProjects = visibleProjects.filter { it.id in selectedIds }
            BulkSelectionActionBar(
                selectedCount = selectedProjects.size,
                allSelected = visibleProjects.isNotEmpty() && selectedProjects.size == visibleProjects.size,
                onToggleSelectAll = {
                    selectedIds = if (selectedProjects.size == visibleProjects.size) {
                        emptySet()
                    } else {
                        visibleProjects.map { it.id }.toSet()
                    }
                },
                onBulkMove = {
                    if (selectedIds.isNotEmpty()) {
                        movingProjectIds = selectedIds
                    }
                },
                onBulkShare = {
                    if (selectedProjects.isNotEmpty()) {
                        shareBatch(selectedProjects, activeFolder?.name)
                    }
                },
            )
        }
    }

    val lightbox = previewingProject
    if (lightbox != null) {
        PhotoLightboxDialog(
            project = lightbox,
            folderName = lightbox.folderId?.let { folderMap[it]?.name },
            onShare = { context.startActivity(viewModel.buildShareIntentForProject(lightbox)) },
            onMove = {
                previewingProject = null
                movingProjectIds = setOf(lightbox.id)
            },
            onEdit = {
                previewingProject = null
                viewModel.openSavedProjectForEdit(lightbox, onLoaded = callbacks.onOpenEditor)
            },
            onDismiss = { previewingProject = null },
        )
    }

    val toMove = movingProjectIds
    if (toMove != null) {
        MoveToFolderDialog(
            photoCount = toMove.size,
            folders = folders,
            onSelectFolder = { targetId ->
                movingProjectIds = null
                viewModel.moveProjectsToFolder(toMove, targetId) {
                    Toast.makeText(context, context.getString(R.string.folder_moved_toast), Toast.LENGTH_SHORT).show()
                }
                exitSelection()
            },
            onCreateNewAndMove = {
                pendingMoveAfterCreate = toMove
                movingProjectIds = null
                showCreateFolderDialog = true
            },
            onDismiss = { movingProjectIds = null },
        )
    }

    if (showCreateFolderDialog) {
        FolderNameDialog(
            title = stringResource(R.string.folder_create_title),
            confirmLabel = stringResource(R.string.folder_create_confirm),
            initialValue = "",
            existingFolders = folders,
            onConfirm = { newName ->
                showCreateFolderDialog = false
                val moveIds = pendingMoveAfterCreate
                pendingMoveAfterCreate = null
                viewModel.createFolder(newName) { created ->
                    if (created != null) {
                        if (!moveIds.isNullOrEmpty()) {
                            viewModel.moveProjectsToFolder(moveIds, created.id) {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.folder_moved_toast),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                            exitSelection()
                        }
                        viewModel.selectFolderFilter(FolderFilter.Specific(created.id))
                    }
                }
            },
            onDismiss = {
                showCreateFolderDialog = false
                pendingMoveAfterCreate = null
            },
        )
    }

    val optFolder = optionsFolder
    if (optFolder != null) {
        SeniorActionDialog(
            title = stringResource(R.string.folder_options_title, optFolder.name),
            onDismiss = { optionsFolder = null },
            actions = listOf(
                SeniorDialogAction(
                    label = stringResource(R.string.folder_option_rename),
                    tone = SeniorActionTone.PRIMARY_CORAL,
                    onClick = {
                        optionsFolder = null
                        renamingFolder = optFolder
                    },
                ),
                SeniorDialogAction(
                    label = stringResource(R.string.folder_option_delete),
                    tone = SeniorActionTone.DESTRUCTIVE,
                    onClick = {
                        optionsFolder = null
                        deletingFolder = optFolder
                    },
                ),
                SeniorDialogAction(
                    label = stringResource(R.string.saved_delete_confirm_no),
                    tone = SeniorActionTone.NEUTRAL,
                    onClick = { optionsFolder = null },
                ),
            ),
        )
    }

    val renameTarget = renamingFolder
    if (renameTarget != null) {
        FolderNameDialog(
            title = stringResource(R.string.folder_rename_title),
            confirmLabel = stringResource(R.string.folder_rename_confirm),
            initialValue = renameTarget.name,
            existingFolders = folders,
            ignoreFolderId = renameTarget.id,
            onConfirm = { updatedName ->
                renamingFolder = null
                viewModel.renameFolder(renameTarget.id, updatedName)
            },
            onDismiss = { renamingFolder = null },
        )
    }

    val deleteFolderTarget = deletingFolder
    if (deleteFolderTarget != null) {
        SeniorActionDialog(
            title = stringResource(R.string.folder_delete_title, deleteFolderTarget.name),
            body = stringResource(R.string.folder_delete_body),
            onDismiss = { deletingFolder = null },
            actions = listOf(
                SeniorDialogAction(
                    label = stringResource(R.string.folder_delete_yes),
                    tone = SeniorActionTone.DESTRUCTIVE,
                    onClick = {
                        deletingFolder = null
                        viewModel.deleteFolder(deleteFolderTarget.id)
                    },
                ),
                SeniorDialogAction(
                    label = stringResource(R.string.saved_delete_confirm_no),
                    tone = SeniorActionTone.NEUTRAL,
                    onClick = { deletingFolder = null },
                ),
            ),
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
private fun SavedPhotosHeader(
    selectionMode: Boolean,
    selectedCount: Int,
    onExitSelection: () -> Unit,
    updateState: com.tiendakids.studiocam.ui.UpdateUiState,
    onInstallUpdate: (com.tiendakids.studiocam.domain.update.ReleaseInfo) -> Unit,
    onRetryUpdate: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val studioColors = LocalStudioColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (selectionMode) {
                stringResource(R.string.folder_selected_count, selectedCount)
            } else {
                stringResource(R.string.saved_title)
            },
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        if (selectionMode) {
            Button(
                onClick = onExitSelection,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = studioColors.softInputFill,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                modifier = Modifier.heightIn(min = 44.dp),
            ) {
                Text(stringResource(R.string.folder_btn_done), fontWeight = FontWeight.Bold)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TopBarUpdateAndInfoActions(
                    callbacks = TopBarUpdateCallbacks(
                        updateState = updateState,
                        onInstallUpdate = onInstallUpdate,
                        onRetryCheck = onRetryUpdate,
                        onOpenAbout = onOpenAbout,
                    ),
                )
            }
        }
    }
}

@Composable
private fun FolderChipStrip(
    totalCount: Int,
    unfiledCount: Int,
    folders: List<PhotoFolder>,
    folderCounts: Map<String?, Int>,
    activeFilter: FolderFilter,
    onSelectFilter: (FolderFilter) -> Unit,
    onCreateNew: () -> Unit,
) {
    val studioColors = LocalStudioColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FolderFilterPill(
            label = "${stringResource(R.string.folder_all)} ($totalCount)",
            selected = activeFilter == FolderFilter.All,
            onClick = { onSelectFilter(FolderFilter.All) },
        )
        FolderFilterPill(
            label = "${stringResource(R.string.folder_unfiled)} ($unfiledCount)",
            selected = activeFilter == FolderFilter.Unfiled,
            onClick = { onSelectFilter(FolderFilter.Unfiled) },
        )
        folders.forEach { folder ->
            val count = folderCounts[folder.id] ?: 0
            FolderFilterPill(
                label = "📁 ${folder.name} ($count)",
                selected = activeFilter == FolderFilter.Specific(folder.id),
                onClick = { onSelectFilter(FolderFilter.Specific(folder.id)) },
            )
        }
        Surface(
            color = studioColors.accentCoral.copy(alpha = 0.14f),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .heightIn(min = 42.dp)
                .clip(RoundedCornerShape(22.dp))
                .clickable(onClick = onCreateNew),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            ) {
                Text(
                    text = stringResource(R.string.folder_new_chip),
                    color = studioColors.accentCoral,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun FolderFilterPill(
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
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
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
private fun FolderToolbarStrip(
    activeFolder: PhotoFolder?,
    visibleCount: Int,
    onShareFolder: () -> Unit,
    onStartSelection: () -> Unit,
    onOpenFolderOptions: () -> Unit,
) {
    if (activeFolder == null && visibleCount == 0) return
    val studioColors = LocalStudioColors.current
    val showIcons = LargeFontPolicy.shouldShowCompactButtonIcon(LocalConfiguration.current.fontScale)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (activeFolder != null && visibleCount > 0) {
            Button(
                onClick = onShareFolder,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = studioColors.whatsappGreen,
                    contentColor = Color.White,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                if (showIcons) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Text(
                    text = stringResource(R.string.folder_share_all, visibleCount),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(start = if (showIcons) 8.dp else 0.dp),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (visibleCount > 0) {
                Button(
                    onClick = onStartSelection,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                ) {
                    if (showIcons) {
                        Icon(Icons.Rounded.Checklist, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = stringResource(R.string.folder_btn_select),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = if (showIcons) 6.dp else 0.dp),
                    )
                }
            }
            if (activeFolder != null) {
                Button(
                    onClick = onOpenFolderOptions,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = studioColors.softInputFill,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                ) {
                    if (showIcons) {
                        Icon(Icons.Rounded.MoreHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = stringResource(R.string.folder_btn_options),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = if (showIcons) 6.dp else 0.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun BulkSelectionActionBar(
    selectedCount: Int,
    allSelected: Boolean,
    onToggleSelectAll: () -> Unit,
    onBulkMove: () -> Unit,
    onBulkShare: () -> Unit,
) {
    val studioColors = LocalStudioColors.current
    val showIcons = LargeFontPolicy.shouldShowCompactButtonIcon(LocalConfiguration.current.fontScale)
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 12.dp,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onToggleSelectAll,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = studioColors.softInputFill,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp),
            ) {
                Text(
                    text = stringResource(
                        if (allSelected) R.string.folder_btn_clear_sel else R.string.folder_btn_select_all,
                    ),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onBulkMove,
                    enabled = selectedCount > 0,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = studioColors.accentCoral,
                        contentColor = Color.White,
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                ) {
                    if (showIcons) {
                        Icon(Icons.Rounded.DriveFileMove, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = stringResource(R.string.folder_bulk_move, selectedCount),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = if (showIcons) 5.dp else 0.dp),
                    )
                }

                Button(
                    onClick = onBulkShare,
                    enabled = selectedCount > 0,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = studioColors.whatsappGreen,
                        contentColor = Color.White,
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1.15f).heightIn(min = 50.dp),
                ) {
                    if (showIcons) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = stringResource(R.string.folder_bulk_share, selectedCount),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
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
private fun PhotoLightboxDialog(
    project: SavedPhotoProject,
    folderName: String?,
    onShare: () -> Unit,
    onMove: () -> Unit,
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
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = PresetCatalog.byId(project.metadata.preset).displayName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!folderName.isNullOrBlank()) {
                            Text(
                                text = "📁 $folderName",
                                style = MaterialTheme.typography.labelMedium,
                                color = studioColors.accentCoral,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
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
                    onClick = onMove,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = studioColors.softInputFill,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                ) {
                    Icon(Icons.Rounded.DriveFileMove, contentDescription = null)
                    Text(
                        text = stringResource(R.string.folder_move_single_title),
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SavedProjectCard(
    project: SavedPhotoProject,
    folderLabel: String?,
    selectionMode: Boolean,
    selected: Boolean,
    actions: SavedCardActionCallbacks,
) {
    val studioColors = LocalStudioColors.current
    val showIcons = LargeFontPolicy.shouldShowCompactButtonIcon(LocalConfiguration.current.fontScale)
    val thumb by produceState<Bitmap?>(initialValue = null, key1 = project.renderedPath, key2 = project.createdAtMillis) {
        value = withContext(Dispatchers.IO) {
            val opts = BitmapFactory.Options().apply { inSampleSize = 3 }
            BitmapFactory.decodeFile(project.renderedPath, opts)
        }
    }
    val headline = project.metadata.aiDescription.trim()
        .ifEmpty { project.metadata.productTitle.trim() }
        .ifEmpty { PresetCatalog.byId(project.metadata.preset).displayName }
    val price = PriceFormatter.resolve(project.metadata.regularPrice, project.metadata.offerPrice)
    val infoLine = listOfNotNull(
        project.metadata.sizeRange.takeIf { it.isNotBlank() },
        price.mainPrice,
    ).joinToString(" • ")

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = if (selected) BorderStroke(3.dp, studioColors.accentCoral) else null,
        shadowElevation = if (selected) 8.dp else 4.dp,
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(studioColors.skeletonBase)
                    .combinedClickable(
                        onClick = { if (selectionMode) actions.onToggleSelect() else actions.onPreview() },
                        onLongClick = actions.onLongPress,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                val bmp = thumb
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = headline,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                if (selectionMode) {
                    Surface(
                        color = if (selected) studioColors.accentCoral else Color(0x9914151D),
                        shape = CircleShape,
                        border = BorderStroke(2.dp, Color.White),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .size(32.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                } else {
                    IconButton(
                        onClick = actions.onDelete,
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

                if (!folderLabel.isNullOrBlank()) {
                    Surface(
                        color = Color(0xCC14151D),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = folderLabel,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = headline,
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

                if (!selectionMode) {
                    Button(
                        onClick = actions.onShare,
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = studioColors.whatsappGreen,
                            contentColor = studioColors.onWhatsappGreen,
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp),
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
                        onClick = actions.onMove,
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = studioColors.softInputFill,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp),
                    ) {
                        if (showIcons) {
                            Icon(Icons.Rounded.DriveFileMove, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Text(
                            text = stringResource(R.string.folder_btn_move),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = if (showIcons) 5.dp else 0.dp),
                        )
                    }

                    Button(
                        onClick = actions.onEdit,
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = studioColors.softInputFill,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp),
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
}

@Composable
private fun EmptySavedState(
    title: String,
    body: String,
    showStylesCta: Boolean,
    onGoToStyles: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val studioColors = LocalStudioColors.current
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = CircleShape,
            shadowElevation = 4.dp,
            modifier = Modifier.size(76.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = null,
                    tint = studioColors.accentCoral,
                    modifier = Modifier.size(34.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (showStylesCta) {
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
}

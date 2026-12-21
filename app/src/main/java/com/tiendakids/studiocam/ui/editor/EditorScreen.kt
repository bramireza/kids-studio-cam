package com.tiendakids.studiocam.ui.editor

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tiendakids.studiocam.R
import com.tiendakids.studiocam.domain.imaging.EnhancementMode
import com.tiendakids.studiocam.domain.model.AspectRatioFormat
import com.tiendakids.studiocam.domain.model.PresetCatalog
import com.tiendakids.studiocam.domain.model.PresetDefinition
import com.tiendakids.studiocam.domain.model.SavedPhotoProject
import com.tiendakids.studiocam.imaging.BackgroundPainter
import com.tiendakids.studiocam.ui.StudioViewModel
import com.tiendakids.studiocam.ui.components.LargeFontPolicy
import com.tiendakids.studiocam.ui.components.SeniorActionDialog
import com.tiendakids.studiocam.ui.components.SeniorActionTone
import com.tiendakids.studiocam.ui.components.SeniorDialogAction
import com.tiendakids.studiocam.ui.saved.FolderNameDialog
import com.tiendakids.studiocam.ui.theme.LocalStudioColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class EditorCallbacks(
    val onBack: () -> Unit,
    val onTakeAnother: () -> Unit,
    val onOpenSavedPhotos: () -> Unit,
    val onOpenSettings: () -> Unit,
)

private val QuickSizePresets = listOf("0 a 12m", "Tallas 2 al 8", "Tallas 4 al 12", "Tallas 10 al 16")
private val QuickBadgePresets = listOf("100% ALGODÓN", "NUEVO", "OFERTA", "")

@Composable
fun EditorScreen(
    viewModel: StudioViewModel,
    callbacks: EditorCallbacks,
) {
    val state by viewModel.editorState.collectAsState()
    val context = LocalContext.current
    val studioColors = LocalStudioColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by remember { mutableIntStateOf(0) }
    var showUnsavedDialog by remember { mutableStateOf(false) }

    val handleExit: () -> Unit = {
        if (state.isDirty && state.previewBitmap != null) {
            showUnsavedDialog = true
        } else {
            callbacks.onBack()
        }
    }

    // Intercept Android Back gesture so Mom never loses unsaved edits!
    BackHandler(enabled = state.savedConfirmation == null) {
        handleExit()
    }

    LaunchedEffect(state.statusMessage) {
        val message = state.statusMessage ?: return@LaunchedEffect
        if (!state.isProcessing) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearStatusMessage()
        }
    }

    // Full-screen celebratory saved preview when Mom taps "Guardar"!
    val confirmedProject = state.savedConfirmation
    if (confirmedProject != null) {
        SavedPhotoConfirmationScreen(
            project = confirmedProject,
            onShareWhatsApp = {
                context.startActivity(viewModel.buildShareIntentForProject(confirmedProject))
            },
            onTakeAnother = {
                viewModel.dismissSavedConfirmation()
                callbacks.onTakeAnother()
            },
            onOpenLibrary = {
                viewModel.dismissSavedConfirmation()
                callbacks.onOpenSavedPhotos()
            },
            onKeepEditing = { viewModel.dismissSavedConfirmation() },
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        modifier = Modifier.imePadding(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .statusBarsPadding(),
        ) {
            // Top bar with crystal-clear Save Status Pill ("Sin guardar" vs "✓ Guardada")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = CircleShape,
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = handleExit),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.editor_back),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                // Clear status badge so Mom ALWAYS knows if her edit is saved
                Surface(
                    color = if (state.isDirty) Color(0xFFFFF0D9) else Color(0xFFDDF5E6),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(horizontal = 8.dp),
                ) {
                    Text(
                        text = stringResource(
                            if (state.isDirty) R.string.editor_status_unsaved else R.string.editor_status_saved,
                        ),
                        color = if (state.isDirty) Color(0xFF9A4D00) else Color(0xFF146B34),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = CircleShape,
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = callbacks.onOpenSettings),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Storefront,
                            contentDescription = stringResource(R.string.camera_btn_store),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            // PINNED STUDIO PREVIEW
            PinnedPreviewStage(
                viewModel = viewModel,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .heightIn(min = 140.dp)
                    .padding(horizontal = 18.dp, vertical = 6.dp),
            )

            // MODERN ROUNDED BOTTOM SHEET
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 16.dp,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(top = 12.dp),
                ) {
                    // 1-word tabs ("Fondo" | "Luz" | "Precio") -> NEVER clip even at 200% font scale!
                    ModernSegmentedBar(
                        tabs = listOf(
                            stringResource(R.string.editor_tab_style),
                            stringResource(R.string.editor_tab_light),
                            stringResource(R.string.editor_tab_price),
                        ),
                        selectedIndex = selectedTab,
                        onSelect = { selectedTab = it },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        when (selectedTab) {
                            0 -> StyleTabPanel(viewModel = viewModel)
                            1 -> LightAndSizeTabPanel(viewModel = viewModel)
                            else -> SizesAndPriceTabPanel(viewModel = viewModel)
                        }
                    }

                    CompactActionBar(
                        isProcessing = state.isProcessing,
                        onSave = { viewModel.saveAndShowPreview() },
                        onShare = {
                            viewModel.shareWithoutDuplicateDownload { intent ->
                                context.startActivity(intent)
                            }
                        },
                    )
                }
            }
        }
    }

    if (showUnsavedDialog) {
        SeniorActionDialog(
            title = stringResource(R.string.editor_unsaved_title),
            body = stringResource(R.string.editor_unsaved_body),
            onDismiss = { showUnsavedDialog = false },
            actions = listOf(
                SeniorDialogAction(
                    label = stringResource(R.string.editor_unsaved_save_exit),
                    tone = SeniorActionTone.PRIMARY_GREEN,
                    onClick = {
                        showUnsavedDialog = false
                        viewModel.saveAndExit { callbacks.onBack() }
                    },
                ),
                SeniorDialogAction(
                    label = stringResource(R.string.editor_unsaved_stay),
                    tone = SeniorActionTone.NEUTRAL,
                    onClick = { showUnsavedDialog = false },
                ),
                SeniorDialogAction(
                    label = stringResource(R.string.editor_unsaved_discard),
                    tone = SeniorActionTone.DESTRUCTIVE,
                    onClick = {
                        showUnsavedDialog = false
                        callbacks.onBack()
                    },
                ),
            ),
        )
    }
}

@Composable
private fun SavedPhotoConfirmationScreen(
    project: SavedPhotoProject,
    onShareWhatsApp: () -> Unit,
    onTakeAnother: () -> Unit,
    onOpenLibrary: () -> Unit,
    onKeepEditing: () -> Unit,
) {
    val studioColors = LocalStudioColors.current
    val preview by produceState<android.graphics.Bitmap?>(initialValue = null, project.renderedPath, project.createdAtMillis) {
        value = withContext(Dispatchers.IO) {
            BitmapFactory.decodeFile(project.renderedPath)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Surface(
            color = Color(0xFFDDF5E6),
            shape = RoundedCornerShape(22.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = Color(0xFF147D3B),
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = stringResource(R.string.saved_sheet_title),
                    color = Color(0xFF115E2D),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }

        Text(
            text = stringResource(R.string.saved_sheet_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = studioColors.canvasStage,
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth().heightIn(min = 260.dp, max = 380.dp),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                val bmp = preview
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = stringResource(R.string.editor_preview_cd),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(8.dp).clip(RoundedCornerShape(18.dp)),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Button(
            onClick = onShareWhatsApp,
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = studioColors.whatsappGreen,
                contentColor = Color.White,
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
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
            onClick = onTakeAnother,
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = studioColors.accentCoral,
                contentColor = Color.White,
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
        ) {
            Icon(Icons.Rounded.CameraAlt, contentDescription = null)
            Text(
                text = stringResource(R.string.saved_sheet_another),
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(start = 8.dp),
            )
        }

        Button(
            onClick = onOpenLibrary,
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = studioColors.softInputFill,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
            Text(
                text = stringResource(R.string.saved_sheet_library),
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(start = 8.dp),
            )
        }

        TextButton(
            onClick = onKeepEditing,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.saved_sheet_keep_editing), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ModernSegmentedBar(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val studioColors = LocalStudioColors.current
    Surface(
        color = studioColors.softInputFill,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            tabs.forEachIndexed { idx, title ->
                val active = selectedIndex == idx
                Surface(
                    color = if (active) MaterialTheme.colorScheme.surface else Color.Transparent,
                    shape = RoundedCornerShape(14.dp),
                    shadowElevation = if (active) 3.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelect(idx) },
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                        Text(
                            text = title,
                            color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 14.sp,
                            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PinnedPreviewStage(
    viewModel: StudioViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.editorState.collectAsState()
    val studioColors = LocalStudioColors.current

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = studioColors.canvasStage,
        shadowElevation = 6.dp,
        modifier = modifier.pointerInput(Unit) {
            detectTransformGestures { _, pan, zoom, _ ->
                viewModel.updateMetadata { current ->
                    current.copy(
                        productScale = (current.productScale * zoom).coerceIn(0.5f, 1.8f),
                        offsetXRatio = (current.offsetXRatio + pan.x / 1000f).coerceIn(-0.35f, 0.35f),
                        offsetYRatio = (current.offsetYRatio + pan.y / 1000f).coerceIn(-0.35f, 0.35f),
                    )
                }
            }
        },
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Crossfade(
                targetState = state.previewBitmap,
                animationSpec = tween(durationMillis = 160),
                label = "previewCrossfade",
            ) { preview ->
                if (preview != null) {
                    Image(
                        bitmap = preview.asImageBitmap(),
                        contentDescription = stringResource(R.string.editor_preview_cd),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(6.dp).clip(RoundedCornerShape(18.dp)),
                    )
                }
            }
            if (state.isProcessing) {
                Surface(
                    color = Color(0xE014151D),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp, modifier = Modifier.size(20.dp))
                        Text(
                            text = state.statusMessage ?: stringResource(R.string.editor_processing),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StyleTabPanel(viewModel: StudioViewModel) {
    val state by viewModel.editorState.collectAsState()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PresetCatalog.all().forEach { preset ->
                CompactPresetTile(
                    preset = preset,
                    selected = state.metadata.preset == preset.id,
                    onSelect = {
                        viewModel.updateMetadata { current ->
                            current.copy(
                                preset = preset.id,
                                badgeText = current.badgeText.ifBlank { preset.defaultBadge },
                            )
                        }
                    },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AspectRatioFormat.entries.forEach { format ->
                ModernOptionPill(
                    label = format.label,
                    selected = state.metadata.format == format,
                    onClick = { viewModel.updateMetadata { it.copy(format = format) } },
                )
            }
        }
    }
}

@Composable
private fun CompactPresetTile(
    preset: PresetDefinition,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val studioColors = LocalStudioColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .width(78.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onSelect),
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            border = if (selected) BorderStroke(3.dp, studioColors.accentCoral) else null,
            shadowElevation = if (selected) 5.dp else 1.dp,
            modifier = Modifier.size(66.dp),
        ) {
            Image(
                painter = painterResource(BackgroundPainter.drawableFor(preset.id)),
                contentDescription = preset.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Text(
            text = preset.displayName,
            fontSize = 11.sp,
            color = if (selected) studioColors.accentCoral else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LightAndSizeTabPanel(viewModel: StudioViewModel) {
    val state by viewModel.editorState.collectAsState()
    val studioColors = LocalStudioColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = { viewModel.retouchGarmentWithAi() },
            enabled = !state.isRetouchingAi && !state.isProcessing,
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = studioColors.actionPrimary,
                contentColor = studioColors.onActionPrimary,
            ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            if (state.isRetouchingAi) {
                CircularProgressIndicator(
                    color = studioColors.onActionPrimary,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(18.dp),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = stringResource(
                    when {
                        state.isRetouchingAi -> R.string.editor_retouch_loading
                        state.hasAiRetouch -> R.string.editor_btn_ai_retouch_again
                        else -> R.string.editor_btn_ai_retouch
                    },
                ),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(start = 8.dp),
            )
        }

        if (state.hasAiRetouch) {
            Button(
                onClick = { viewModel.toggleAiRetouch() },
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (state.useAiRetouch) Color(0xFFDDF5E6) else studioColors.softInputFill,
                    contentColor = if (state.useAiRetouch) Color(0xFF146B34) else MaterialTheme.colorScheme.onSurface,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
            ) {
                Text(
                    text = stringResource(
                        if (state.useAiRetouch) R.string.editor_retouch_toggle_on else R.string.editor_retouch_toggle_off,
                    ),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EnhancementMode.entries.forEach { mode ->
                ModernOptionPill(
                    label = mode.label,
                    selected = state.metadata.enhancementMode == mode,
                    onClick = { viewModel.updateMetadata { it.copy(enhancementMode = mode) } },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                Triple(Icons.Rounded.Remove, stringResource(R.string.editor_btn_smaller)) {
                    viewModel.updateMetadata { it.copy(productScale = (it.productScale - 0.1f).coerceAtLeast(0.5f)) }
                },
                Triple(Icons.Rounded.CenterFocusStrong, stringResource(R.string.editor_btn_center)) {
                    viewModel.updateMetadata { it.copy(productScale = 1.0f, offsetXRatio = 0f, offsetYRatio = 0f) }
                },
                Triple(Icons.Rounded.Add, stringResource(R.string.editor_btn_larger)) {
                    viewModel.updateMetadata { it.copy(productScale = (it.productScale + 0.1f).coerceAtMost(1.8f)) }
                },
            ).forEach { (icon, label, action) ->
                Surface(
                    color = studioColors.softInputFill,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = action),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 7.dp),
                    ) {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SizesAndPriceTabPanel(viewModel: StudioViewModel) {
    val state by viewModel.editorState.collectAsState()
    val folders by viewModel.folders.collectAsState()
    val meta = state.metadata
    val studioColors = LocalStudioColors.current
    var showNewFolderDialog by remember { mutableStateOf(false) }
    val fieldColors = TextFieldDefaults.colors(
        focusedContainerColor = studioColors.softInputFill,
        unfocusedContainerColor = studioColors.softInputFill,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { viewModel.describeGarmentWithAi() },
            enabled = !state.isDescribingAi && !state.isProcessing,
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = studioColors.actionPrimary,
                contentColor = studioColors.onActionPrimary,
            ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            if (state.isDescribingAi) {
                CircularProgressIndicator(
                    color = studioColors.onActionPrimary,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(18.dp),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = stringResource(
                    when {
                        state.isDescribingAi -> R.string.editor_ai_loading
                        meta.aiDescription.isNotBlank() -> R.string.editor_btn_ai_redesc
                        else -> R.string.editor_btn_ai_describe
                    },
                ),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(start = 8.dp),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            QuickSizePresets.forEach { presetSize ->
                ModernOptionPill(
                    label = presetSize,
                    selected = meta.sizeRange == presetSize,
                    onClick = { viewModel.updateMetadata { it.copy(sizeRange = presetSize) } },
                )
            }
            QuickBadgePresets.forEach { tag ->
                val label = tag.ifEmpty { stringResource(R.string.editor_no_badge) }
                ModernOptionPill(
                    label = label,
                    selected = meta.badgeText == tag,
                    onClick = { viewModel.updateMetadata { it.copy(badgeText = tag) } },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextField(
                value = meta.regularPrice,
                onValueChange = { value -> viewModel.updateMetadata(debounce = true) { it.copy(regularPrice = value) } },
                label = {
                    Text(
                        text = stringResource(R.string.editor_field_regular_price),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                placeholder = { Text(stringResource(R.string.editor_field_regular_hint), maxLines = 1) },
                prefix = { Text("S/ ", fontWeight = FontWeight.Bold) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.weight(1f),
            )
            TextField(
                value = meta.offerPrice,
                onValueChange = { value -> viewModel.updateMetadata(debounce = true) { it.copy(offerPrice = value) } },
                label = {
                    Text(
                        text = stringResource(R.string.editor_field_offer_price),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                placeholder = { Text(stringResource(R.string.editor_field_offer_hint), maxLines = 1) },
                prefix = { Text("S/ ", fontWeight = FontWeight.Bold) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.weight(1f),
            )
        }

        TextField(
            value = meta.sizeRange,
            onValueChange = { value -> viewModel.updateMetadata(debounce = true) { it.copy(sizeRange = value) } },
            label = {
                Text(
                    text = stringResource(R.string.editor_field_sizes),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth(),
        )

        val garmentDescription = meta.aiDescription.ifBlank { meta.productTitle }
        TextField(
            value = garmentDescription,
            onValueChange = { value ->
                viewModel.updateMetadata(reRender = false) {
                    it.copy(aiDescription = value, productTitle = "")
                }
            },
            label = {
                Text(
                    text = stringResource(R.string.editor_field_description),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            placeholder = {
                Text(
                    text = stringResource(R.string.editor_field_description_hint),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            minLines = 2,
            maxLines = 3,
            shape = RoundedCornerShape(14.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth(),
        )

        Text(
            text = stringResource(R.string.editor_folder_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ModernOptionPill(
                label = stringResource(R.string.folder_unfiled),
                selected = state.targetFolderId == null,
                onClick = { viewModel.setEditorFolder(null) },
            )
            folders.forEach { folder ->
                ModernOptionPill(
                    label = "📁 ${folder.name}",
                    selected = state.targetFolderId == folder.id,
                    onClick = { viewModel.setEditorFolder(folder.id) },
                )
            }
            ModernOptionPill(
                label = stringResource(R.string.folder_new_chip),
                selected = false,
                onClick = { showNewFolderDialog = true },
            )
        }
    }

    if (showNewFolderDialog) {
        FolderNameDialog(
            title = stringResource(R.string.folder_create_title),
            confirmLabel = stringResource(R.string.folder_create_confirm),
            initialValue = "",
            existingFolders = folders,
            onConfirm = { folderName ->
                showNewFolderDialog = false
                viewModel.createFolder(folderName) { created ->
                    if (created != null) {
                        viewModel.setEditorFolder(created.id)
                    }
                }
            },
            onDismiss = { showNewFolderDialog = false },
        )
    }
}

@Composable
private fun ModernOptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val studioColors = LocalStudioColors.current
    Surface(
        color = if (selected) studioColors.actionPrimary else studioColors.softInputFill,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Text(
                text = label,
                color = if (selected) studioColors.onActionPrimary else MaterialTheme.colorScheme.onSurface,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun CompactActionBar(
    isProcessing: Boolean,
    onSave: () -> Unit,
    onShare: () -> Unit,
) {
    val studioColors = LocalStudioColors.current
    val showIcons = LargeFontPolicy.shouldShowCompactButtonIcon(LocalConfiguration.current.fontScale)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Button(
            onClick = onSave,
            enabled = !isProcessing,
            shape = RoundedCornerShape(26.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = studioColors.accentCoral,
                contentColor = Color.White,
            ),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
            modifier = Modifier.weight(1f).heightIn(min = 52.dp),
        ) {
            if (showIcons) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Text(
                text = stringResource(R.string.editor_btn_save),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = if (showIcons) 6.dp else 0.dp),
            )
        }

        Button(
            onClick = onShare,
            enabled = !isProcessing,
            shape = RoundedCornerShape(26.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = studioColors.whatsappGreen,
                contentColor = studioColors.onWhatsappGreen,
            ),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
            modifier = Modifier.weight(1.25f).heightIn(min = 52.dp),
        ) {
            if (showIcons) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Text(
                text = stringResource(R.string.editor_btn_share),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = if (showIcons) 6.dp else 0.dp),
            )
        }
    }
}

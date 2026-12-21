package com.tiendakids.studiocam.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.integerResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tiendakids.studiocam.R
import com.tiendakids.studiocam.domain.imaging.EnhancementMode
import com.tiendakids.studiocam.domain.model.AspectRatioFormat
import com.tiendakids.studiocam.domain.model.PresetCatalog
import com.tiendakids.studiocam.domain.model.PresetDefinition
import com.tiendakids.studiocam.imaging.BackgroundPainter
import com.tiendakids.studiocam.ui.StudioViewModel

data class EditorCallbacks(
    val onBackToCamera: () -> Unit,
    val onOpenSettings: () -> Unit,
)

private val QuickSizePresets = listOf("0 a 12m", "Talles 2 al 8", "Talles 4 al 12", "Talles 10 al 16")
private val QuickBadgePresets = listOf("100% ALGODÓN", "NUEVO INGRESO", "OFERTA", "")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    viewModel: StudioViewModel,
    callbacks: EditorCallbacks,
) {
    val state by viewModel.editorState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusMessage) {
        val message = state.statusMessage ?: return@LaunchedEffect
        if (!state.isProcessing) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.editor_title),
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = callbacks.onBackToCamera) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.editor_back),
                        )
                    }
                },
                actions = {
                    TextButton(onClick = callbacks.onOpenSettings) {
                        Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(20.dp))
                        Text(
                            text = stringResource(R.string.camera_btn_store),
                            modifier = Modifier.padding(start = 6.dp),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            PreviewCanvasCard(viewModel = viewModel, modifier = Modifier.fillMaxWidth())

            Text(
                text = stringResource(R.string.editor_step_enhance),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            EnhancementSelectorRow(viewModel = viewModel)

            Text(
                text = stringResource(R.string.editor_step_style),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            PresetThumbnailGrid(viewModel = viewModel)

            Text(
                text = stringResource(R.string.editor_step_adjust),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            SimpleSizeControls(viewModel = viewModel)
            FormatSelectorRow(viewModel = viewModel)

            Text(
                text = stringResource(R.string.editor_step_details),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            ProductFieldsSection(viewModel = viewModel)

            ExportActionsBar(
                isProcessing = state.isProcessing,
                onSave = { viewModel.saveHighRes { } },
                onShare = {
                    viewModel.saveHighRes { uri ->
                        context.startActivity(viewModel.buildShareIntent(uri))
                    }
                },
            )
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun PreviewCanvasCard(
    viewModel: StudioViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.editorState.collectAsState()
    val ratio = state.metadata.format.widthPx.toFloat() / state.metadata.format.heightPx.toFloat()

    Surface(
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 2.dp,
        modifier = modifier
            .aspectRatio(ratio.coerceIn(0.68f, 1.0f))
            .pointerInput(Unit) {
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
        Box(
            modifier = Modifier.fillMaxSize().background(Color(0xFFEBE4D8)),
            contentAlignment = Alignment.Center,
        ) {
            val preview = state.previewBitmap
            if (preview != null) {
                Image(
                    bitmap = preview.asImageBitmap(),
                    contentDescription = stringResource(R.string.editor_preview_cd),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (state.isProcessing) {
                Surface(
                    color = Color(0xCC2B2623),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(color = Color.White)
                        Text(
                            text = state.statusMessage ?: stringResource(R.string.editor_processing),
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EnhancementSelectorRow(viewModel: StudioViewModel) {
    val state by viewModel.editorState.collectAsState()
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        EnhancementMode.entries.forEach { mode ->
            FilterChip(
                selected = state.metadata.enhancementMode == mode,
                onClick = { viewModel.updateMetadata { it.copy(enhancementMode = mode) } },
                label = { Text(mode.label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) },
            )
        }
    }
}

@Composable
private fun PresetThumbnailGrid(viewModel: StudioViewModel) {
    val state by viewModel.editorState.collectAsState()
    val columns = integerResource(R.integer.preset_grid_columns)
    val rows = PresetCatalog.all().chunked(columns)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { rowPresets ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowPresets.forEach { preset ->
                    PresetThumbnailCard(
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
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun PresetThumbnailCard(
    preset: PresetDefinition,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (selected) 3.dp else 1.5.dp,
            color = if (selected) Color(0xFF258A4E) else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = modifier
            .height(68.dp)
            .clickable(onClick = onSelect),
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Image(
                painter = painterResource(BackgroundPainter.drawableFor(preset.id)),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(10.dp)),
            )
            Text(
                text = preset.displayName,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun SimpleSizeControls(viewModel: StudioViewModel) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = {
                viewModel.updateMetadata { it.copy(productScale = (it.productScale - 0.1f).coerceAtLeast(0.5f)) }
            },
            modifier = Modifier.weight(1f).height(50.dp),
        ) {
            Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.editor_btn_smaller), fontSize = 13.sp)
        }
        OutlinedButton(
            onClick = {
                viewModel.updateMetadata { it.copy(productScale = 1.0f, offsetXRatio = 0f, offsetYRatio = 0f) }
            },
            modifier = Modifier.weight(1f).height(50.dp),
        ) {
            Icon(Icons.Default.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.editor_btn_center), fontSize = 13.sp)
        }
        OutlinedButton(
            onClick = {
                viewModel.updateMetadata { it.copy(productScale = (it.productScale + 0.1f).coerceAtMost(1.8f)) }
            },
            modifier = Modifier.weight(1f).height(50.dp),
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.editor_btn_larger), fontSize = 13.sp)
        }
    }
}

@Composable
private fun FormatSelectorRow(viewModel: StudioViewModel) {
    val state by viewModel.editorState.collectAsState()
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AspectRatioFormat.entries.forEach { format ->
            FilterChip(
                selected = state.metadata.format == format,
                onClick = { viewModel.updateMetadata { it.copy(format = format) } },
                label = { Text(format.label, fontSize = 14.sp) },
            )
        }
    }
}

@Composable
private fun ProductFieldsSection(viewModel: StudioViewModel) {
    val state by viewModel.editorState.collectAsState()
    val meta = state.metadata

    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        QuickSizePresets.forEach { presetSize ->
            FilterChip(
                selected = meta.sizeRange == presetSize,
                onClick = { viewModel.updateMetadata { it.copy(sizeRange = presetSize) } },
                label = { Text(presetSize, fontSize = 14.sp) },
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedTextField(
            value = meta.sizeRange,
            onValueChange = { value -> viewModel.updateMetadata(debounce = true) { it.copy(sizeRange = value) } },
            label = { Text(stringResource(R.string.editor_field_sizes)) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = meta.priceText,
            onValueChange = { value -> viewModel.updateMetadata(debounce = true) { it.copy(priceText = value) } },
            label = { Text(stringResource(R.string.editor_field_price)) },
            placeholder = { Text(stringResource(R.string.editor_field_price_hint)) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        QuickBadgePresets.forEach { tag ->
            val label = tag.ifEmpty { stringResource(R.string.editor_no_badge) }
            FilterChip(
                selected = meta.badgeText == tag,
                onClick = { viewModel.updateMetadata { it.copy(badgeText = tag) } },
                label = { Text(label, fontSize = 13.sp) },
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedTextField(
            value = meta.productTitle,
            onValueChange = { value -> viewModel.updateMetadata(debounce = true) { it.copy(productTitle = value) } },
            label = { Text(stringResource(R.string.editor_field_title)) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = meta.badgeText,
            onValueChange = { value -> viewModel.updateMetadata(debounce = true) { it.copy(badgeText = value) } },
            label = { Text(stringResource(R.string.editor_field_badge)) },
            placeholder = { Text(stringResource(R.string.editor_field_badge_hint)) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ExportActionsBar(
    isProcessing: Boolean,
    onSave: () -> Unit,
    onShare: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = onShare,
            enabled = !isProcessing,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF258A4E),
                contentColor = Color.White,
            ),
            modifier = Modifier.fillMaxWidth().height(58.dp),
        ) {
            Icon(Icons.Default.Share, contentDescription = null)
            Text(
                text = stringResource(R.string.editor_btn_share),
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp),
            )
        }

        OutlinedButton(
            onClick = onSave,
            enabled = !isProcessing,
            modifier = Modifier.fillMaxWidth().height(54.dp),
        ) {
            Icon(Icons.Default.Download, contentDescription = null)
            Text(
                text = stringResource(R.string.editor_btn_save),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

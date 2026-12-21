package com.tiendakids.studiocam.ui.editor

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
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
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.tiendakids.studiocam.domain.model.AspectRatioFormat
import com.tiendakids.studiocam.domain.model.PresetCatalog
import com.tiendakids.studiocam.ui.StudioViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    viewModel: StudioViewModel,
    onBackToCamera: () -> Unit,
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
                title = { Text("Editar producto") },
                navigationIcon = {
                    IconButton(onClick = onBackToCamera) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PreviewCanvasCard(
                viewModel = viewModel,
                modifier = Modifier.fillMaxWidth(),
            )

            PresetSelectorRow(viewModel = viewModel)
            FormatSelectorRow(viewModel = viewModel)
            ProductFieldsSection(viewModel = viewModel)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = { viewModel.saveHighRes { } },
                    enabled = !state.isProcessing,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.Download, contentDescription = null)
                    Text("Guardar", modifier = Modifier.padding(start = 6.dp))
                }

                Button(
                    onClick = {
                        viewModel.saveHighRes { uri ->
                            context.startActivity(viewModel.buildShareIntent(uri))
                        }
                    },
                    enabled = !state.isProcessing,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Text("Compartir", modifier = Modifier.padding(start = 6.dp))
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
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

    Box(
        modifier = modifier
            .aspectRatio(ratio.coerceIn(0.65f, 1.0f))
            .background(Color(0xFFEBE4D8))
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
        contentAlignment = Alignment.Center,
    ) {
        val preview = state.previewBitmap
        if (preview != null) {
            Image(
                bitmap = preview.asImageBitmap(),
                contentDescription = "Vista previa de producto",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (state.isProcessing) {
            CircularProgressIndicator()
        }
    }
}

@Composable
private fun PresetSelectorRow(viewModel: StudioViewModel) {
    val state by viewModel.editorState.collectAsState()
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PresetCatalog.all().forEach { preset ->
            FilterChip(
                selected = state.metadata.preset == preset.id,
                onClick = {
                    viewModel.updateMetadata { it.copy(preset = preset.id) }
                },
                label = { Text(preset.displayName) },
            )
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
                onClick = {
                    viewModel.updateMetadata { it.copy(format = format) }
                },
                label = { Text(format.label) },
            )
        }
    }
}

@Composable
private fun ProductFieldsSection(viewModel: StudioViewModel) {
    val state by viewModel.editorState.collectAsState()
    val meta = state.metadata

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedTextField(
            value = meta.sizeRange,
            onValueChange = { value -> viewModel.updateMetadata { it.copy(sizeRange = value) } },
            label = { Text("Talles") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = meta.priceText,
            onValueChange = { value -> viewModel.updateMetadata { it.copy(priceText = value) } },
            label = { Text("Precio") },
            placeholder = { Text("$19.900") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedTextField(
            value = meta.productTitle,
            onValueChange = { value -> viewModel.updateMetadata { it.copy(productTitle = value) } },
            label = { Text("Prenda") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = meta.badgeText,
            onValueChange = { value -> viewModel.updateMetadata { it.copy(badgeText = value) } },
            label = { Text("Etiqueta") },
            placeholder = { Text("OFERTA / ALGODÓN") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
    }
}

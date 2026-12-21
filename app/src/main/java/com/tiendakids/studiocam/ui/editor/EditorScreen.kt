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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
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
    val onBack: () -> Unit,
    val onOpenSettings: () -> Unit,
)

private val QuickSizePresets = listOf("0 a 12m", "Tallas 2 al 8", "Tallas 4 al 12", "Tallas 10 al 16")
private val QuickBadgePresets = listOf("100% ALGODÓN", "NUEVO", "OFERTA", "")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    viewModel: StudioViewModel,
    callbacks: EditorCallbacks,
) {
    val state by viewModel.editorState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by remember { mutableIntStateOf(0) }

    LaunchedEffect(state.statusMessage) {
        val message = state.statusMessage ?: return@LaunchedEffect
        if (!state.isProcessing) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.editor_title),
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = callbacks.onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.editor_back),
                        )
                    }
                },
                actions = {
                    TextButton(onClick = callbacks.onOpenSettings) {
                        Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            text = stringResource(R.string.camera_btn_store),
                            modifier = Modifier.padding(start = 4.dp),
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
                .padding(padding),
        ) {
            // PINNED PREVIEW: Always fills available top half and NEVER scrolls off-screen
            PinnedPreviewStage(
                viewModel = viewModel,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            )

            // COMPACT TABBED CONTROL DECK: Fits cleanly in one single screen
            Surface(
                tonalElevation = 3.dp,
                shadowElevation = 8.dp,
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    val tabTitles = listOf(
                        stringResource(R.string.editor_tab_style),
                        stringResource(R.string.editor_tab_light),
                        stringResource(R.string.editor_tab_price),
                    )
                    TabRow(selectedTabIndex = selectedTab) {
                        tabTitles.forEachIndexed { idx, title ->
                            Tab(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                text = {
                                    Text(
                                        text = title,
                                        fontWeight = if (selectedTab == idx) FontWeight.ExtraBold else FontWeight.Medium,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                    )
                                },
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        when (selectedTab) {
                            0 -> StyleTabPanel(viewModel = viewModel)
                            1 -> LightAndSizeTabPanel(viewModel = viewModel)
                            else -> SizesAndPriceTabPanel(viewModel = viewModel)
                        }
                    }

                    CompactActionBar(
                        isProcessing = state.isProcessing,
                        onSave = { viewModel.saveToLibraryAndGallery() },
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
}

@Composable
private fun PinnedPreviewStage(
    viewModel: StudioViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.editorState.collectAsState()
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFFEBE4D8),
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
            val preview = state.previewBitmap
            if (preview != null) {
                Image(
                    bitmap = preview.asImageBitmap(),
                    contentDescription = stringResource(R.string.editor_preview_cd),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(4.dp),
                )
            }
            if (state.isProcessing) {
                Surface(color = Color(0xCC2B2623), shape = RoundedCornerShape(14.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp, modifier = Modifier.size(22.dp))
                        Text(
                            text = state.statusMessage ?: stringResource(R.string.editor_processing),
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                FilterChip(
                    selected = state.metadata.format == format,
                    onClick = { viewModel.updateMetadata { it.copy(format = format) } },
                    label = { Text(format.label, fontSize = 13.sp) },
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
    Surface(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (selected) 3.dp else 1.dp,
            color = if (selected) Color(0xFF258A4E) else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .width(96.dp)
            .clickable(onClick = onSelect),
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Image(
                painter = painterResource(BackgroundPainter.drawableFor(preset.id)),
                contentDescription = preset.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(10.dp)),
            )
            Text(
                text = preset.displayName,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LightAndSizeTabPanel(viewModel: StudioViewModel) {
    val state by viewModel.editorState.collectAsState()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EnhancementMode.entries.forEach { mode ->
                FilterChip(
                    selected = state.metadata.enhancementMode == mode,
                    onClick = { viewModel.updateMetadata { it.copy(enhancementMode = mode) } },
                    label = { Text(mode.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    viewModel.updateMetadata { it.copy(productScale = (it.productScale - 0.1f).coerceAtLeast(0.5f)) }
                },
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(stringResource(R.string.editor_btn_smaller), fontSize = 12.sp, maxLines = 1)
            }
            OutlinedButton(
                onClick = {
                    viewModel.updateMetadata { it.copy(productScale = 1.0f, offsetXRatio = 0f, offsetYRatio = 0f) }
                },
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                Icon(Icons.Default.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(stringResource(R.string.editor_btn_center), fontSize = 12.sp, maxLines = 1)
            }
            OutlinedButton(
                onClick = {
                    viewModel.updateMetadata { it.copy(productScale = (it.productScale + 0.1f).coerceAtMost(1.8f)) }
                },
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(stringResource(R.string.editor_btn_larger), fontSize = 12.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun SizesAndPriceTabPanel(viewModel: StudioViewModel) {
    val state by viewModel.editorState.collectAsState()
    val meta = state.metadata

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            QuickSizePresets.forEach { presetSize ->
                FilterChip(
                    selected = meta.sizeRange == presetSize,
                    onClick = { viewModel.updateMetadata { it.copy(sizeRange = presetSize) } },
                    label = { Text(presetSize, fontSize = 12.sp) },
                )
            }
            QuickBadgePresets.forEach { tag ->
                val label = tag.ifEmpty { stringResource(R.string.editor_no_badge) }
                FilterChip(
                    selected = meta.badgeText == tag,
                    onClick = { viewModel.updateMetadata { it.copy(badgeText = tag) } },
                    label = { Text(label, fontSize = 12.sp) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = meta.regularPrice,
                onValueChange = { value -> viewModel.updateMetadata(debounce = true) { it.copy(regularPrice = value) } },
                label = { Text(stringResource(R.string.editor_field_regular_price), fontSize = 12.sp) },
                placeholder = { Text(stringResource(R.string.editor_field_regular_hint)) },
                prefix = { Text("S/ ", fontWeight = FontWeight.Bold) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = meta.offerPrice,
                onValueChange = { value -> viewModel.updateMetadata(debounce = true) { it.copy(offerPrice = value) } },
                label = { Text(stringResource(R.string.editor_field_offer_price), fontSize = 12.sp) },
                placeholder = { Text(stringResource(R.string.editor_field_offer_hint)) },
                prefix = { Text("S/ ", fontWeight = FontWeight.Bold) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = meta.sizeRange,
                onValueChange = { value -> viewModel.updateMetadata(debounce = true) { it.copy(sizeRange = value) } },
                label = { Text(stringResource(R.string.editor_field_sizes), fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = meta.badgeText,
                onValueChange = { value -> viewModel.updateMetadata(debounce = true) { it.copy(badgeText = value) } },
                label = { Text(stringResource(R.string.editor_field_badge), fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f),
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedButton(
            onClick = onSave,
            enabled = !isProcessing,
            modifier = Modifier.weight(1f).height(52.dp),
        ) {
            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(
                text = stringResource(R.string.editor_btn_save),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 6.dp),
            )
        }

        Button(
            onClick = onShare,
            enabled = !isProcessing,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF258A4E),
                contentColor = Color.White,
            ),
            modifier = Modifier.weight(1.3f).height(52.dp),
        ) {
            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(
                text = stringResource(R.string.editor_btn_share),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
    }
}

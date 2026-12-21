package com.tiendakids.studiocam.ui.editor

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Download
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
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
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
import com.tiendakids.studiocam.ui.theme.LocalStudioColors

data class EditorCallbacks(
    val onBack: () -> Unit,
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
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.imePadding(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .statusBarsPadding(),
        ) {
            // Minimal modern top controls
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
                        .clickable(onClick = callbacks.onBack),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.editor_back),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.editor_title),
                    style = MaterialTheme.typography.titleMedium,
                )

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(onClick = callbacks.onOpenSettings),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Storefront,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.camera_btn_store),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }

            // PINNED STUDIO PREVIEW: Always visible above the sleek control sheet
            PinnedPreviewStage(
                viewModel = viewModel,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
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
                        .heightIn(min = 42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelect(idx) },
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                        Text(
                            text = title,
                            color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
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
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = action),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    ) {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(start = 4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SizesAndPriceTabPanel(viewModel: StudioViewModel) {
    val state by viewModel.editorState.collectAsState()
    val meta = state.metadata
    val studioColors = LocalStudioColors.current
    val fieldColors = TextFieldDefaults.colors(
        focusedContainerColor = studioColors.softInputFill,
        unfocusedContainerColor = studioColors.softInputFill,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                label = { Text(stringResource(R.string.editor_field_regular_price), fontSize = 12.sp) },
                placeholder = { Text(stringResource(R.string.editor_field_regular_hint)) },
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
                label = { Text(stringResource(R.string.editor_field_offer_price), fontSize = 12.sp) },
                placeholder = { Text(stringResource(R.string.editor_field_offer_hint)) },
                prefix = { Text("S/ ", fontWeight = FontWeight.Bold) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextField(
                value = meta.sizeRange,
                onValueChange = { value -> viewModel.updateMetadata(debounce = true) { it.copy(sizeRange = value) } },
                label = { Text(stringResource(R.string.editor_field_sizes), fontSize = 12.sp) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.weight(1f),
            )
            TextField(
                value = meta.badgeText,
                onValueChange = { value -> viewModel.updateMetadata(debounce = true) { it.copy(badgeText = value) } },
                label = { Text(stringResource(R.string.editor_field_badge), fontSize = 12.sp) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.weight(1f),
            )
        }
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
                containerColor = studioColors.softInputFill,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            modifier = Modifier.weight(1f).heightIn(min = 52.dp),
        ) {
            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(
                text = stringResource(R.string.editor_btn_save),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(start = 6.dp),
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
            modifier = Modifier.weight(1.3f).heightIn(min = 52.dp),
        ) {
            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(
                text = stringResource(R.string.editor_btn_share),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
    }
}

package com.tiendakids.studiocam.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tiendakids.studiocam.R
import com.tiendakids.studiocam.data.AppUpdateManager
import com.tiendakids.studiocam.data.ExportRequest
import com.tiendakids.studiocam.data.MediaStoreExporter
import com.tiendakids.studiocam.data.StoreConfigRepository
import com.tiendakids.studiocam.domain.imaging.EnhancementMode
import com.tiendakids.studiocam.domain.model.AspectRatioFormat
import com.tiendakids.studiocam.domain.model.PhotoMetadata
import com.tiendakids.studiocam.domain.model.PresetCatalog
import com.tiendakids.studiocam.domain.model.PresetId
import com.tiendakids.studiocam.domain.model.StoreConfig
import com.tiendakids.studiocam.domain.model.ValidationResult
import com.tiendakids.studiocam.domain.update.ReleaseInfo
import com.tiendakids.studiocam.domain.update.UpdateDecision
import com.tiendakids.studiocam.imaging.GarmentPhotoEnhancer
import com.tiendakids.studiocam.imaging.RenderCompositionRequest
import com.tiendakids.studiocam.imaging.SubjectCutoutProcessor
import com.tiendakids.studiocam.imaging.TemplateCanvasRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class EditorUiState(
    val isProcessing: Boolean = false,
    val previewBitmap: Bitmap? = null,
    val metadata: PhotoMetadata = PhotoMetadata(),
    val statusMessage: String? = null,
    val lastSavedUri: Uri? = null,
)

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data object UpToDate : UpdateUiState
    data class Available(val release: ReleaseInfo) : UpdateUiState
    data object Downloading : UpdateUiState
    data object Error : UpdateUiState
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {
    private val configRepository = StoreConfigRepository(application)
    private val cutoutProcessor = SubjectCutoutProcessor()
    private val enhancer = GarmentPhotoEnhancer()
    private val renderer = TemplateCanvasRenderer(application)
    private val exporter = MediaStoreExporter(application)
    private val updateManager = AppUpdateManager(application)

    val storeConfig: StateFlow<StoreConfig> = configRepository.configFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StoreConfig(),
    )

    private val _selectedPreset = MutableStateFlow(PresetId.BOUTIQUE_PASTEL)
    val selectedPreset: StateFlow<PresetId> = _selectedPreset.asStateFlow()

    private val _galleryPreviews = MutableStateFlow<Map<PresetId, Bitmap>>(emptyMap())
    val galleryPreviews: StateFlow<Map<PresetId, Bitmap>> = _galleryPreviews.asStateFlow()

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState.asStateFlow()

    private val _updateState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()

    private var rawCutout: Bitmap? = null
    private val enhancedCache = mutableMapOf<EnhancementMode, Bitmap>()
    private var cachedLogoBitmap: Bitmap? = null
    private var cachedLogoUri: String? = null
    private var renderJob: Job? = null

    init {
        viewModelScope.launch {
            storeConfig.collectLatest { config ->
                _selectedPreset.value = config.defaultPreset
                rebuildGalleryPreviews(config)
            }
        }
    }

    fun selectPresetForCapture(presetId: PresetId) {
        _selectedPreset.value = presetId
    }

    fun processCapturedPhoto(sourceBitmap: Bitmap) {
        viewModelScope.launch {
            val config = storeConfig.value
            val chosenPreset = _selectedPreset.value
            val presetDef = PresetCatalog.byId(chosenPreset)
            val initialMetadata = PhotoMetadata(
                preset = chosenPreset,
                format = config.defaultFormat,
                badgeText = config.defaultBadge.ifBlank { presetDef.defaultBadge },
                enhancementMode = EnhancementMode.ESTUDIO,
            )
            enhancedCache.clear()
            rawCutout = null

            _editorState.update {
                it.copy(
                    isProcessing = true,
                    previewBitmap = null,
                    metadata = initialMetadata,
                    statusMessage = getApplication<Application>().getString(R.string.editor_processing),
                    lastSavedUri = null,
                )
            }

            runCatching {
                val cutout = cutoutProcessor.extractGarment(sourceBitmap)
                rawCutout = cutout.cutoutBitmap
                val enhanced = getOrEnhance(cutout.cutoutBitmap, initialMetadata.enhancementMode)
                renderPreview(enhanced, initialMetadata, config)
            }.onFailure { err ->
                _editorState.update {
                    it.copy(
                        isProcessing = false,
                        statusMessage = err.localizedMessage ?: "Error",
                    )
                }
            }
        }
    }

    fun updateMetadata(debounce: Boolean = false, transform: (PhotoMetadata) -> PhotoMetadata) {
        val next = transform(_editorState.value.metadata)
        _editorState.update { it.copy(metadata = next, lastSavedUri = null) }
        val baseCutout = rawCutout ?: return

        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            if (debounce) delay(110L)
            val enhanced = getOrEnhance(baseCutout, next.enhancementMode)
            renderPreview(enhanced, next, storeConfig.value)
        }
    }

    fun saveHighRes(onSaved: (Uri) -> Unit) {
        val baseCutout = rawCutout ?: return
        val metadata = _editorState.value.metadata
        val app = getApplication<Application>()
        viewModelScope.launch {
            _editorState.update {
                it.copy(isProcessing = true, statusMessage = app.getString(R.string.editor_saving))
            }
            runCatching {
                val config = storeConfig.value
                val logo = loadLogoIfNeeded(config.logoUri)
                val enhanced = getOrEnhance(baseCutout, metadata.enhancementMode)
                val fullRes = withContext(Dispatchers.Default) {
                    renderer.render(
                        RenderCompositionRequest(
                            cutoutBitmap = enhanced,
                            config = config,
                            metadata = metadata,
                            logoBitmap = logo,
                            previewScaleDown = 1.0f,
                        ),
                    )
                }
                val uri = exporter.saveToGallery(ExportRequest(bitmap = fullRes))
                fullRes.recycle()
                uri
            }.onSuccess { uri ->
                _editorState.update {
                    it.copy(
                        isProcessing = false,
                        lastSavedUri = uri,
                        statusMessage = app.getString(R.string.editor_saved_ok),
                    )
                }
                onSaved(uri)
            }.onFailure { err ->
                _editorState.update {
                    it.copy(
                        isProcessing = false,
                        statusMessage = err.localizedMessage ?: "Error",
                    )
                }
            }
        }
    }

    fun buildShareIntent(uri: Uri): Intent = exporter.buildShareIntent(
        imageUri = uri,
        caption = listOf(
            storeConfig.value.storeName,
            _editorState.value.metadata.productTitle,
            _editorState.value.metadata.sizeRange,
            _editorState.value.metadata.priceText,
        ).filter { it.isNotBlank() }.joinToString(" • "),
    )

    fun saveStoreConfig(config: StoreConfig, onResult: (ValidationResult) -> Unit) {
        viewModelScope.launch {
            val result = configRepository.save(config)
            if (result == ValidationResult.Valid) {
                val baseCutout = rawCutout
                if (baseCutout != null) {
                    val meta = _editorState.value.metadata
                    val enhanced = getOrEnhance(baseCutout, meta.enhancementMode)
                    renderPreview(enhanced, meta, config)
                }
            }
            onResult(result)
        }
    }

    fun checkForUpdates() {
        viewModelScope.launch {
            _updateState.value = UpdateUiState.Checking
            runCatching { updateManager.checkForUpdate() }
                .onSuccess { decision ->
                    _updateState.value = when (decision) {
                        is UpdateDecision.UpdateAvailable -> UpdateUiState.Available(decision.release)
                        UpdateDecision.UpToDate -> UpdateUiState.UpToDate
                        is UpdateDecision.InvalidMetadata -> UpdateUiState.Error
                    }
                }
                .onFailure {
                    _updateState.value = UpdateUiState.Error
                }
        }
    }

    fun downloadAndInstallUpdate(release: ReleaseInfo, onReadyToInstall: (Intent) -> Unit) {
        viewModelScope.launch {
            _updateState.value = UpdateUiState.Downloading
            runCatching {
                val apkUri = updateManager.downloadAndVerify(release)
                updateManager.buildInstallIntent(apkUri)
            }.onSuccess { intent ->
                _updateState.value = UpdateUiState.Available(release)
                onReadyToInstall(intent)
            }.onFailure {
                _updateState.value = UpdateUiState.Error
            }
        }
    }

    fun clearStatusMessage() {
        _editorState.update { it.copy(statusMessage = null) }
    }

    override fun onCleared() {
        cutoutProcessor.close()
        super.onCleared()
    }

    private suspend fun rebuildGalleryPreviews(config: StoreConfig) {
        val logo = loadLogoIfNeeded(config.logoUri)
        val previews = withContext(Dispatchers.Default) {
            val sample = BitmapFactory.decodeResource(
                getApplication<Application>().resources,
                R.drawable.sample_garment,
            )
            val result = linkedMapOf<PresetId, Bitmap>()
            for (preset in PresetCatalog.all()) {
                val sampleMeta = PhotoMetadata(
                    productTitle = "Conjunto Algodón",
                    sizeRange = "Talles 2 al 8",
                    priceText = "$19.900",
                    badgeText = preset.defaultBadge,
                    preset = preset.id,
                    format = AspectRatioFormat.SQUARE_1_1,
                )
                result[preset.id] = renderer.render(
                    RenderCompositionRequest(
                        cutoutBitmap = sample,
                        config = config,
                        metadata = sampleMeta,
                        logoBitmap = logo,
                        previewScaleDown = 0.36f,
                    ),
                )
            }
            sample.recycle()
            result
        }
        _galleryPreviews.value = previews
    }

    private suspend fun getOrEnhance(cutout: Bitmap, mode: EnhancementMode): Bitmap {
        if (mode == EnhancementMode.ORIGINAL) return cutout
        enhancedCache[mode]?.let { return it }
        val enhanced = enhancer.enhance(cutout, mode)
        enhancedCache[mode] = enhanced
        return enhanced
    }

    private suspend fun renderPreview(cutout: Bitmap, metadata: PhotoMetadata, config: StoreConfig) {
        val logo = loadLogoIfNeeded(config.logoUri)
        val preview = withContext(Dispatchers.Default) {
            renderer.render(
                RenderCompositionRequest(
                    cutoutBitmap = cutout,
                    config = config,
                    metadata = metadata,
                    logoBitmap = logo,
                    previewScaleDown = 0.50f,
                ),
            )
        }
        _editorState.update {
            it.copy(isProcessing = false, previewBitmap = preview, statusMessage = null)
        }
    }

    private suspend fun loadLogoIfNeeded(uriString: String?): Bitmap? {
        if (uriString.isNullOrBlank()) {
            cachedLogoUri = null
            cachedLogoBitmap = null
            return null
        }
        if (uriString == cachedLogoUri && cachedLogoBitmap != null) {
            return cachedLogoBitmap
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(uriString)
                getApplication<Application>().contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }.getOrNull().also { bmp ->
                cachedLogoUri = uriString
                cachedLogoBitmap = bmp
            }
        }
    }
}

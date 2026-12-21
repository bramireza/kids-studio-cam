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
import com.tiendakids.studiocam.data.PhotoProjectRepository
import com.tiendakids.studiocam.data.SaveProjectRequest
import com.tiendakids.studiocam.data.StoreConfigRepository
import com.tiendakids.studiocam.domain.imaging.EnhancementMode
import com.tiendakids.studiocam.domain.model.AspectRatioFormat
import com.tiendakids.studiocam.domain.model.PhotoMetadata
import com.tiendakids.studiocam.domain.model.PresetCatalog
import com.tiendakids.studiocam.domain.model.PresetId
import com.tiendakids.studiocam.domain.model.PriceFormatter
import com.tiendakids.studiocam.domain.model.SavedPhotoProject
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
    val activeProjectId: String? = null,
    val isProcessing: Boolean = false,
    val previewBitmap: Bitmap? = null,
    val metadata: PhotoMetadata = PhotoMetadata(),
    val statusMessage: String? = null,
    val isDirty: Boolean = true,
)

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data object UpToDate : UpdateUiState
    data class Available(val release: ReleaseInfo) : UpdateUiState
    data class Downloading(val progressPercent: Int) : UpdateUiState
    data object Error : UpdateUiState
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {
    private val configRepository = StoreConfigRepository(application)
    private val projectRepository = PhotoProjectRepository(application)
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

    private val _savedProjects = MutableStateFlow<List<SavedPhotoProject>>(emptyList())
    val savedProjects: StateFlow<List<SavedPhotoProject>> = _savedProjects.asStateFlow()

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState.asStateFlow()

    private val _updateState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()

    private val _startupUpdatePopup = MutableStateFlow<ReleaseInfo?>(null)
    val startupUpdatePopup: StateFlow<ReleaseInfo?> = _startupUpdatePopup.asStateFlow()

    private var rawCutout: Bitmap? = null
    private var lastSavedProject: SavedPhotoProject? = null
    private val enhancedCache = mutableMapOf<EnhancementMode, Bitmap>()
    private var cachedLogoBitmap: Bitmap? = null
    private var cachedLogoUri: String? = null
    private var renderJob: Job? = null

    init {
        viewModelScope.launch { refreshSavedProjects() }
        viewModelScope.launch {
            storeConfig.collectLatest { config ->
                _selectedPreset.value = config.defaultPreset
                rebuildGalleryPreviews(config)
            }
        }
        checkForUpdates(isStartup = true)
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
            lastSavedProject = null

            _editorState.update {
                it.copy(
                    activeProjectId = null,
                    isProcessing = true,
                    previewBitmap = null,
                    metadata = initialMetadata,
                    statusMessage = getApplication<Application>().getString(R.string.editor_processing),
                    isDirty = true,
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

    fun openSavedProjectForEdit(project: SavedPhotoProject, onLoaded: () -> Unit) {
        viewModelScope.launch {
            enhancedCache.clear()
            lastSavedProject = project
            _editorState.update {
                it.copy(
                    activeProjectId = project.id,
                    isProcessing = true,
                    previewBitmap = null,
                    metadata = project.metadata,
                    statusMessage = getApplication<Application>().getString(R.string.editor_processing),
                    isDirty = false,
                )
            }
            onLoaded()

            val cutout = projectRepository.loadCutout(project)
            if (cutout == null) {
                _editorState.update { it.copy(isProcessing = false, statusMessage = "Error cargando recorte") }
                return@launch
            }
            rawCutout = cutout
            val enhanced = getOrEnhance(cutout, project.metadata.enhancementMode)
            renderPreview(enhanced, project.metadata, storeConfig.value)
        }
    }

    fun updateMetadata(debounce: Boolean = false, transform: (PhotoMetadata) -> PhotoMetadata) {
        val next = transform(_editorState.value.metadata)
        _editorState.update { it.copy(metadata = next, isDirty = true) }
        val baseCutout = rawCutout ?: return

        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            if (debounce) delay(110L)
            val enhanced = getOrEnhance(baseCutout, next.enhancementMode)
            renderPreview(enhanced, next, storeConfig.value)
        }
    }

    fun saveToLibraryAndGallery() {
        persistProject(exportToPhoneGallery = true, onReady = null)
    }

    fun shareWithoutDuplicateDownload(onReadyIntent: (Intent) -> Unit) {
        val current = lastSavedProject
        if (current != null && !_editorState.value.isDirty) {
            onReadyIntent(buildShareIntentForProject(current))
            return
        }
        persistProject(exportToPhoneGallery = false) { saved ->
            onReadyIntent(buildShareIntentForProject(saved))
        }
    }

    fun buildShareIntentForProject(project: SavedPhotoProject): Intent {
        val uri = projectRepository.shareUriFor(project)
        val price = PriceFormatter.resolve(project.metadata.regularPrice, project.metadata.offerPrice)
        val priceCaption = when {
            price.strikethroughPrice != null && price.mainPrice != null ->
                "Antes ${price.strikethroughPrice} • Ahora ${price.mainPrice}"
            price.mainPrice != null -> price.mainPrice
            else -> ""
        }
        val caption = listOf(
            storeConfig.value.storeName,
            project.metadata.sizeRange,
            priceCaption,
        ).filter { it.isNotBlank() }.joinToString(" • ")
        return exporter.buildShareIntent(imageUri = uri, caption = caption)
    }

    fun deleteSavedProject(projectId: String) {
        viewModelScope.launch {
            projectRepository.delete(projectId)
            if (lastSavedProject?.id == projectId) {
                lastSavedProject = null
            }
            refreshSavedProjects()
        }
    }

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

    fun checkForUpdates(isStartup: Boolean = false) {
        viewModelScope.launch {
            if (!isStartup) {
                _updateState.value = UpdateUiState.Checking
            }
            runCatching { updateManager.checkForUpdate() }
                .onSuccess { decision ->
                    when (decision) {
                        is UpdateDecision.UpdateAvailable -> {
                            _updateState.value = UpdateUiState.Available(decision.release)
                            if (isStartup && updateManager.shouldShowStartupPopup(decision.release.versionCode)) {
                                updateManager.markStartupPopupShown(decision.release.versionCode)
                                _startupUpdatePopup.value = decision.release
                            }
                        }
                        UpdateDecision.UpToDate -> {
                            if (!isStartup) _updateState.value = UpdateUiState.UpToDate
                        }
                        is UpdateDecision.InvalidMetadata -> {
                            if (!isStartup) _updateState.value = UpdateUiState.Error
                        }
                    }
                }
                .onFailure {
                    if (!isStartup) _updateState.value = UpdateUiState.Error
                }
        }
    }

    fun dismissStartupUpdatePopup() {
        _startupUpdatePopup.value = null
    }

    fun downloadAndInstallUpdate(release: ReleaseInfo, onReadyToInstall: (Intent) -> Unit) {
        _startupUpdatePopup.value = null
        viewModelScope.launch {
            _updateState.value = UpdateUiState.Downloading(progressPercent = 0)
            runCatching {
                val apkUri = updateManager.downloadAndVerify(release) { pct ->
                    _updateState.value = UpdateUiState.Downloading(progressPercent = pct)
                }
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

    private fun persistProject(
        exportToPhoneGallery: Boolean,
        onReady: ((SavedPhotoProject) -> Unit)?,
    ) {
        val baseCutout = rawCutout ?: return
        val metadata = _editorState.value.metadata
        val app = getApplication<Application>()
        viewModelScope.launch {
            _editorState.update {
                it.copy(
                    isProcessing = true,
                    statusMessage = app.getString(
                        if (exportToPhoneGallery) R.string.editor_saving else R.string.editor_preparing_share,
                    ),
                )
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
                val saved = projectRepository.save(
                    SaveProjectRequest(
                        existingId = _editorState.value.activeProjectId,
                        cutoutBitmap = baseCutout,
                        renderedBitmap = fullRes,
                        metadata = metadata,
                    ),
                )
                if (exportToPhoneGallery) {
                    exporter.saveToGallery(ExportRequest(bitmap = fullRes))
                }
                fullRes.recycle()
                saved
            }.onSuccess { saved ->
                lastSavedProject = saved
                refreshSavedProjects()
                _editorState.update {
                    it.copy(
                        activeProjectId = saved.id,
                        isProcessing = false,
                        isDirty = false,
                        statusMessage = if (exportToPhoneGallery) app.getString(R.string.editor_saved_ok) else null,
                    )
                }
                onReady?.invoke(saved)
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

    private suspend fun refreshSavedProjects() {
        _savedProjects.value = projectRepository.listAll()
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
                    sizeRange = "Tallas 2 al 8",
                    regularPrice = "59.90",
                    offerPrice = if (preset.id == PresetId.CORAL_MENTA) "45.00" else "",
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
                        previewScaleDown = 0.34f,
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
                    previewScaleDown = 0.48f,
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

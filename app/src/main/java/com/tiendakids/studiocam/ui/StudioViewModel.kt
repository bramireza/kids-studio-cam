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
import com.tiendakids.studiocam.data.PhotoFolderRepository
import com.tiendakids.studiocam.data.PhotoProjectRepository
import com.tiendakids.studiocam.data.SaveProjectRequest
import com.tiendakids.studiocam.data.StoreConfigRepository
import com.tiendakids.studiocam.data.ai.GarmentAiDescriber
import com.tiendakids.studiocam.data.ai.GarmentAiRetoucher
import com.tiendakids.studiocam.data.ai.GarmentRetouchResult
import com.tiendakids.studiocam.domain.ai.GarmentAiResult
import com.tiendakids.studiocam.domain.ai.RetouchFailureReason
import com.tiendakids.studiocam.domain.ai.RetouchStageSignature
import com.tiendakids.studiocam.domain.imaging.EnhancementMode
import com.tiendakids.studiocam.domain.model.AspectRatioFormat
import com.tiendakids.studiocam.domain.model.FolderCatalogRules
import com.tiendakids.studiocam.domain.model.FolderFilter
import com.tiendakids.studiocam.domain.model.PhotoFolder
import com.tiendakids.studiocam.domain.model.PhotoMetadata
import com.tiendakids.studiocam.domain.model.PresetCatalog
import com.tiendakids.studiocam.domain.model.PresetId
import com.tiendakids.studiocam.domain.model.SavedPhotoProject
import com.tiendakids.studiocam.domain.model.StoreConfig
import com.tiendakids.studiocam.domain.model.ValidationResult
import com.tiendakids.studiocam.domain.share.FolderCaptionInput
import com.tiendakids.studiocam.domain.share.ShareCaptionInput
import com.tiendakids.studiocam.domain.share.WhatsAppCaptionBuilder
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
    val targetFolderId: String? = null,
    val isProcessing: Boolean = false,
    val isDescribingAi: Boolean = false,
    val isRetouchingAi: Boolean = false,
    val hasAiRetouch: Boolean = false,
    val useAiRetouch: Boolean = false,
    val previewBitmap: Bitmap? = null,
    val metadata: PhotoMetadata = PhotoMetadata(),
    val statusMessage: String? = null,
    val isDirty: Boolean = true,
    val savedConfirmation: SavedPhotoProject? = null,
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
    private val folderRepository = PhotoFolderRepository(application)
    private val cutoutProcessor = SubjectCutoutProcessor()
    private val enhancer = GarmentPhotoEnhancer()
    private val renderer = TemplateCanvasRenderer(application)
    private val exporter = MediaStoreExporter(application)
    private val updateManager = AppUpdateManager(application)
    private val aiDescriber = GarmentAiDescriber()
    private val aiRetoucher = GarmentAiRetoucher()

    val storeConfig: StateFlow<StoreConfig> = configRepository.configFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StoreConfig(),
    )

    private val _selectedPreset = MutableStateFlow(PresetId.ROSA_MADERA)
    val selectedPreset: StateFlow<PresetId> = _selectedPreset.asStateFlow()

    private val _galleryPreviews = MutableStateFlow<Map<PresetId, Bitmap>>(emptyMap())
    val galleryPreviews: StateFlow<Map<PresetId, Bitmap>> = _galleryPreviews.asStateFlow()

    private val _savedProjects = MutableStateFlow<List<SavedPhotoProject>>(emptyList())
    val savedProjects: StateFlow<List<SavedPhotoProject>> = _savedProjects.asStateFlow()

    private val _folders = MutableStateFlow<List<PhotoFolder>>(emptyList())
    val folders: StateFlow<List<PhotoFolder>> = _folders.asStateFlow()

    private val _activeFolderFilter = MutableStateFlow<FolderFilter>(FolderFilter.All)
    val activeFolderFilter: StateFlow<FolderFilter> = _activeFolderFilter.asStateFlow()

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState.asStateFlow()

    private val _updateState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()

    private val _startupUpdatePopup = MutableStateFlow<ReleaseInfo?>(null)
    val startupUpdatePopup: StateFlow<ReleaseInfo?> = _startupUpdatePopup.asStateFlow()

    private var rawCutout: Bitmap? = null
    private var aiRetouchedStage: Bitmap? = null
    private var aiRetouchSignature: RetouchStageSignature? = null
    private var lastSavedProject: SavedPhotoProject? = null
    private val enhancedCache = mutableMapOf<EnhancementMode, Bitmap>()
    private var cachedLogoBitmap: Bitmap? = null
    private var cachedLogoUri: String? = null
    private var renderJob: Job? = null

    init {
        viewModelScope.launch {
            refreshFolders()
            refreshSavedProjects()
        }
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
            aiRetouchedStage = null
            aiRetouchSignature = null
            lastSavedProject = null

            val defaultFolderId = (_activeFolderFilter.value as? FolderFilter.Specific)?.folderId
            _editorState.update {
                it.copy(
                    activeProjectId = null,
                    targetFolderId = defaultFolderId,
                    isProcessing = true,
                    isDescribingAi = false,
                    isRetouchingAi = false,
                    hasAiRetouch = false,
                    useAiRetouch = false,
                    previewBitmap = null,
                    metadata = initialMetadata,
                    statusMessage = getApplication<Application>().getString(R.string.editor_processing),
                    isDirty = true,
                    savedConfirmation = null,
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
            aiRetouchedStage = null
            aiRetouchSignature = null
            lastSavedProject = project
            _editorState.update {
                it.copy(
                    activeProjectId = project.id,
                    targetFolderId = project.folderId,
                    isProcessing = true,
                    isDescribingAi = false,
                    isRetouchingAi = false,
                    hasAiRetouch = false,
                    useAiRetouch = false,
                    previewBitmap = null,
                    metadata = project.metadata,
                    statusMessage = getApplication<Application>().getString(R.string.editor_processing),
                    isDirty = false,
                    savedConfirmation = null,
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

    fun updateMetadata(
        debounce: Boolean = false,
        reRender: Boolean = true,
        transform: (PhotoMetadata) -> PhotoMetadata,
    ) {
        val next = transform(_editorState.value.metadata)
        val stageChanged = aiRetouchSignature != null &&
            RetouchStageSignature.from(next) != aiRetouchSignature
        if (stageChanged) {
            aiRetouchedStage = null
            aiRetouchSignature = null
        }
        _editorState.update {
            it.copy(
                metadata = next,
                isDirty = true,
                savedConfirmation = null,
                hasAiRetouch = if (stageChanged) false else it.hasAiRetouch,
                useAiRetouch = if (stageChanged) false else it.useAiRetouch,
            )
        }
        if (!reRender) return
        val baseCutout = rawCutout ?: return

        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            if (debounce) delay(110L)
            val enhanced = getOrEnhance(baseCutout, next.enhancementMode)
            renderPreview(enhanced, next, storeConfig.value)
        }
    }

    fun retouchGarmentWithAi() {
        val snapshot = _editorState.value
        if (snapshot.isRetouchingAi || snapshot.isProcessing) return
        val baseCutout = rawCutout ?: return
        val meta = snapshot.metadata
        val config = storeConfig.value
        val app = getApplication<Application>()

        _editorState.update { it.copy(isRetouchingAi = true) }
        viewModelScope.launch {
            val enhanced = getOrEnhance(baseCutout, meta.enhancementMode)
            val stageBitmap = withContext(Dispatchers.Default) {
                renderer.renderStageWithoutOverlays(
                    RenderCompositionRequest(
                        cutoutBitmap = enhanced,
                        config = config,
                        metadata = meta,
                    ),
                    maxSidePx = 768,
                )
            }
            val result = aiRetoucher.retouchStage(stageBitmap)
            stageBitmap.recycle()

            when (result) {
                is GarmentRetouchResult.Success -> {
                    aiRetouchedStage = result.bitmap
                    aiRetouchSignature = RetouchStageSignature.from(meta)
                    _editorState.update {
                        it.copy(
                            isRetouchingAi = false,
                            hasAiRetouch = true,
                            useAiRetouch = true,
                            isDirty = true,
                            savedConfirmation = null,
                            statusMessage = app.getString(R.string.editor_retouch_done),
                        )
                    }
                    renderPreview(enhanced, meta, config, clearStatus = false)
                }
                is GarmentRetouchResult.Failure -> {
                    val msgRes = when (result.reason) {
                        RetouchFailureReason.CONTENT_FLAGGED -> R.string.editor_retouch_flagged
                        RetouchFailureReason.DAILY_QUOTA_REACHED -> R.string.editor_retouch_quota
                        RetouchFailureReason.NO_INTERNET -> R.string.editor_retouch_offline
                        RetouchFailureReason.UNAVAILABLE -> R.string.editor_retouch_error
                    }
                    _editorState.update {
                        it.copy(
                            isRetouchingAi = false,
                            statusMessage = app.getString(msgRes),
                        )
                    }
                }
            }
        }
    }

    fun toggleAiRetouch() {
        val snapshot = _editorState.value
        if (!snapshot.hasAiRetouch || aiRetouchedStage == null) return
        val nextUse = !snapshot.useAiRetouch
        _editorState.update { it.copy(useAiRetouch = nextUse, isDirty = true, savedConfirmation = null) }
        val baseCutout = rawCutout ?: return
        viewModelScope.launch {
            val enhanced = getOrEnhance(baseCutout, snapshot.metadata.enhancementMode)
            renderPreview(enhanced, snapshot.metadata, storeConfig.value)
        }
    }

    fun describeGarmentWithAi() {
        val snapshot = _editorState.value
        if (snapshot.isDescribingAi || snapshot.isProcessing) return
        val sourceBitmap = rawCutout ?: snapshot.previewBitmap ?: return
        val category = PresetCatalog.byId(snapshot.metadata.preset).category
        val app = getApplication<Application>()

        _editorState.update { it.copy(isDescribingAi = true) }
        viewModelScope.launch {
            when (val result = aiDescriber.describe(sourceBitmap, category)) {
                is GarmentAiResult.Success -> {
                    val generated = result.suggestion.description.ifBlank { result.suggestion.title }
                    _editorState.update { current ->
                        val updatedMeta = current.metadata.copy(
                            productTitle = "",
                            aiDescription = generated.ifBlank { current.metadata.aiDescription },
                        )
                        current.copy(
                            isDescribingAi = false,
                            metadata = updatedMeta,
                            isDirty = true,
                            savedConfirmation = null,
                            statusMessage = app.getString(R.string.editor_ai_done),
                        )
                    }
                }
                GarmentAiResult.NoInternet -> {
                    _editorState.update {
                        it.copy(
                            isDescribingAi = false,
                            statusMessage = app.getString(R.string.editor_ai_offline),
                        )
                    }
                }
                GarmentAiResult.Unavailable -> {
                    _editorState.update {
                        it.copy(
                            isDescribingAi = false,
                            statusMessage = app.getString(R.string.editor_ai_error),
                        )
                    }
                }
            }
        }
    }

    fun saveAndShowPreview() {
        persistProject(exportToPhoneGallery = true, showConfirmationSheet = true, onReady = null)
    }

    fun saveAndExit(onDone: () -> Unit) {
        persistProject(exportToPhoneGallery = true, showConfirmationSheet = false) {
            onDone()
        }
    }

    fun dismissSavedConfirmation() {
        _editorState.update { it.copy(savedConfirmation = null) }
    }

    fun shareWithoutDuplicateDownload(onReadyIntent: (Intent) -> Unit) {
        val current = lastSavedProject
        if (current != null && !_editorState.value.isDirty) {
            onReadyIntent(buildShareIntentForProject(current))
            return
        }
        persistProject(exportToPhoneGallery = false, showConfirmationSheet = false) { saved ->
            onReadyIntent(buildShareIntentForProject(saved))
        }
    }

    fun buildShareIntentForProject(project: SavedPhotoProject): Intent {
        val uri = projectRepository.shareUriFor(project)
        val caption = WhatsAppCaptionBuilder.build(
            ShareCaptionInput(
                storeName = storeConfig.value.storeName,
                metadata = project.metadata,
            ),
        )
        return exporter.buildShareIntent(imageUri = uri, caption = caption)
    }

    fun setEditorFolder(folderId: String?) {
        _editorState.update { it.copy(targetFolderId = folderId, isDirty = true, savedConfirmation = null) }
    }

    fun selectFolderFilter(filter: FolderFilter) {
        _activeFolderFilter.value = filter
    }

    fun createFolder(name: String, onResult: (PhotoFolder?) -> Unit = {}) {
        viewModelScope.launch {
            val created = folderRepository.create(name)
            if (created != null) {
                refreshFolders()
            }
            onResult(created)
        }
    }

    fun renameFolder(folderId: String, newName: String, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = folderRepository.rename(folderId, newName)
            if (ok) {
                refreshFolders()
            }
            onResult(ok)
        }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch {
            projectRepository.clearFolderFromAll(folderId)
            folderRepository.delete(folderId)
            if ((_activeFolderFilter.value as? FolderFilter.Specific)?.folderId == folderId) {
                _activeFolderFilter.value = FolderFilter.All
            }
            if (_editorState.value.targetFolderId == folderId) {
                _editorState.update { it.copy(targetFolderId = null) }
            }
            refreshFolders()
            refreshSavedProjects()
        }
    }

    fun moveProjectsToFolder(
        projectIds: Set<String>,
        targetFolderId: String?,
        onDone: () -> Unit = {},
    ) {
        if (projectIds.isEmpty()) return
        viewModelScope.launch {
            projectRepository.moveProjects(projectIds, targetFolderId)
            val activeId = _editorState.value.activeProjectId
            if (activeId != null && activeId in projectIds) {
                _editorState.update { it.copy(targetFolderId = targetFolderId) }
            }
            if (lastSavedProject?.id in projectIds) {
                lastSavedProject = lastSavedProject?.copy(folderId = targetFolderId)
            }
            refreshSavedProjects()
            onDone()
        }
    }

    fun buildShareIntentForProjects(
        projects: List<SavedPhotoProject>,
        folderName: String?,
    ): Intent? {
        if (projects.isEmpty()) return null
        if (projects.size == 1) {
            return buildShareIntentForProject(projects.first())
        }
        val batch = projects.take(FolderCatalogRules.MAX_SHARE_BATCH)
        val uris = batch.map { projectRepository.shareUriFor(it) }
        val caption = WhatsAppCaptionBuilder.buildFolderSummary(
            FolderCaptionInput(
                storeName = storeConfig.value.storeName,
                folderName = folderName,
                projects = batch,
            ),
        )
        return exporter.buildMultiShareIntent(imageUris = uris, caption = caption)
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
                    renderPreview(enhanced, meta, config, clearStatus = false)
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
        showConfirmationSheet: Boolean,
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
                val activeAiStage = if (_editorState.value.useAiRetouch) aiRetouchedStage else null
                val fullRes = withContext(Dispatchers.Default) {
                    renderer.render(
                        RenderCompositionRequest(
                            cutoutBitmap = enhanced,
                            config = config,
                            metadata = metadata,
                            logoBitmap = logo,
                            previewScaleDown = 1.0f,
                            aiRetouchedStage = activeAiStage,
                        ),
                    )
                }
                val saved = projectRepository.save(
                    SaveProjectRequest(
                        existingId = _editorState.value.activeProjectId,
                        cutoutBitmap = baseCutout,
                        renderedBitmap = fullRes,
                        metadata = metadata,
                        folderId = _editorState.value.targetFolderId,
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
                        statusMessage = null,
                        savedConfirmation = if (showConfirmationSheet) saved else null,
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

    private suspend fun refreshFolders() {
        _folders.value = folderRepository.listAll()
    }

    private suspend fun rebuildGalleryPreviews(config: StoreConfig) {
        val logo = loadLogoIfNeeded(config.logoUri)
        val sample = withContext(Dispatchers.Default) {
            BitmapFactory.decodeResource(
                getApplication<Application>().resources,
                R.drawable.sample_garment,
            )
        }
        val map = linkedMapOf<PresetId, Bitmap>()
        for (preset in PresetCatalog.all()) {
            val bmp = withContext(Dispatchers.Default) {
                val sampleMeta = PhotoMetadata(
                    productTitle = "Conjunto Algodón",
                    sizeRange = "Tallas 2 al 8",
                    regularPrice = "59.90",
                    offerPrice = if (preset.id == PresetId.CORAL_DURAZNO) "45.00" else "",
                    badgeText = preset.defaultBadge,
                    preset = preset.id,
                    format = AspectRatioFormat.SQUARE_1_1,
                )
                renderer.render(
                    RenderCompositionRequest(
                        cutoutBitmap = sample,
                        config = config,
                        metadata = sampleMeta,
                        logoBitmap = logo,
                        previewScaleDown = 0.22f,
                    ),
                )
            }
            map[preset.id] = bmp
            if (map.size % 4 == 0 || map.size == PresetCatalog.all().size) {
                _galleryPreviews.value = map.toMap()
            }
        }
        sample.recycle()
    }

    private suspend fun getOrEnhance(cutout: Bitmap, mode: EnhancementMode): Bitmap {
        if (mode == EnhancementMode.ORIGINAL) return cutout
        enhancedCache[mode]?.let { return it }
        val enhanced = enhancer.enhance(cutout, mode)
        enhancedCache[mode] = enhanced
        return enhanced
    }

    private suspend fun renderPreview(
        cutout: Bitmap,
        metadata: PhotoMetadata,
        config: StoreConfig,
        clearStatus: Boolean = true,
    ) {
        val logo = loadLogoIfNeeded(config.logoUri)
        val activeAiStage = if (_editorState.value.useAiRetouch) aiRetouchedStage else null
        val preview = withContext(Dispatchers.Default) {
            renderer.render(
                RenderCompositionRequest(
                    cutoutBitmap = cutout,
                    config = config,
                    metadata = metadata,
                    logoBitmap = logo,
                    previewScaleDown = 0.72f,
                    aiRetouchedStage = activeAiStage,
                ),
            )
        }
        _editorState.update {
            it.copy(
                isProcessing = false,
                previewBitmap = preview,
                statusMessage = if (clearStatus) null else it.statusMessage,
            )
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

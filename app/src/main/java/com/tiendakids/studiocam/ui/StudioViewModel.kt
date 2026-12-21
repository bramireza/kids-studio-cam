package com.tiendakids.studiocam.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tiendakids.studiocam.data.ExportRequest
import com.tiendakids.studiocam.data.MediaStoreExporter
import com.tiendakids.studiocam.data.StoreConfigRepository
import com.tiendakids.studiocam.domain.model.PhotoMetadata
import com.tiendakids.studiocam.domain.model.StoreConfig
import com.tiendakids.studiocam.domain.model.ValidationResult
import com.tiendakids.studiocam.imaging.RenderCompositionRequest
import com.tiendakids.studiocam.imaging.SubjectCutoutProcessor
import com.tiendakids.studiocam.imaging.TemplateCanvasRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

class StudioViewModel(application: Application) : AndroidViewModel(application) {
    private val configRepository = StoreConfigRepository(application)
    private val cutoutProcessor = SubjectCutoutProcessor()
    private val renderer = TemplateCanvasRenderer()
    private val exporter = MediaStoreExporter(application)

    val storeConfig: StateFlow<StoreConfig> = configRepository.configFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StoreConfig(),
    )

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState.asStateFlow()

    private var currentCutout: Bitmap? = null
    private var cachedLogoBitmap: Bitmap? = null
    private var cachedLogoUri: String? = null

    fun processCapturedPhoto(sourceBitmap: Bitmap) {
        viewModelScope.launch {
            val config = storeConfig.value
            val initialMetadata = PhotoMetadata(
                preset = config.defaultPreset,
                format = config.defaultFormat,
                badgeText = config.defaultBadge,
            )
            _editorState.update {
                it.copy(
                    isProcessing = true,
                    metadata = initialMetadata,
                    statusMessage = "Recortando prenda...",
                    lastSavedUri = null,
                )
            }

            runCatching {
                val cutout = cutoutProcessor.extractGarment(sourceBitmap)
                currentCutout = cutout.cutoutBitmap
                renderPreview(cutout.cutoutBitmap, initialMetadata)
            }.onFailure { err ->
                _editorState.update {
                    it.copy(
                        isProcessing = false,
                        statusMessage = "No se pudo recortar: ${err.localizedMessage ?: "error"}",
                    )
                }
            }
        }
    }

    fun updateMetadata(transform: (PhotoMetadata) -> PhotoMetadata) {
        val next = transform(_editorState.value.metadata)
        _editorState.update { it.copy(metadata = next, lastSavedUri = null) }
        val cutout = currentCutout ?: return
        viewModelScope.launch {
            renderPreview(cutout, next)
        }
    }

    fun saveHighRes(onSaved: (Uri) -> Unit) {
        val cutout = currentCutout ?: return
        val metadata = _editorState.value.metadata
        viewModelScope.launch {
            _editorState.update { it.copy(isProcessing = true, statusMessage = "Exportando alta calidad...") }
            runCatching {
                val logo = loadLogoIfNeeded(storeConfig.value.logoUri)
                val fullRes = withContext(Dispatchers.Default) {
                    renderer.render(
                        RenderCompositionRequest(
                            cutoutBitmap = cutout,
                            config = storeConfig.value,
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
                        statusMessage = "Guardada en Galería",
                    )
                }
                onSaved(uri)
            }.onFailure { err ->
                _editorState.update {
                    it.copy(
                        isProcessing = false,
                        statusMessage = "Error al guardar: ${err.localizedMessage ?: "error"}",
                    )
                }
            }
        }
    }

    fun buildShareIntent(uri: Uri) = exporter.buildShareIntent(
        imageUri = uri,
        caption = listOf(
            _editorState.value.metadata.productTitle,
            _editorState.value.metadata.sizeRange,
            _editorState.value.metadata.priceText,
        ).filter { it.isNotBlank() }.joinToString(" • "),
    )

    fun saveStoreConfig(config: StoreConfig, onResult: (ValidationResult) -> Unit) {
        viewModelScope.launch {
            val result = configRepository.save(config)
            onResult(result)
        }
    }

    fun clearStatusMessage() {
        _editorState.update { it.copy(statusMessage = null) }
    }

    override fun onCleared() {
        cutoutProcessor.close()
        super.onCleared()
    }

    private suspend fun renderPreview(cutout: Bitmap, metadata: PhotoMetadata) {
        val logo = loadLogoIfNeeded(storeConfig.value.logoUri)
        val preview = withContext(Dispatchers.Default) {
            renderer.render(
                RenderCompositionRequest(
                    cutoutBitmap = cutout,
                    config = storeConfig.value,
                    metadata = metadata,
                    logoBitmap = logo,
                    previewScaleDown = 0.55f,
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

package com.tiendakids.studiocam.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import com.tiendakids.studiocam.domain.imaging.EnhancementMode
import com.tiendakids.studiocam.domain.model.AspectRatioFormat
import com.tiendakids.studiocam.domain.model.PhotoMetadata
import com.tiendakids.studiocam.domain.model.PresetId
import com.tiendakids.studiocam.domain.model.SavedPhotoProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class SaveProjectRequest(
    val existingId: String?,
    val cutoutBitmap: Bitmap,
    val renderedBitmap: Bitmap,
    val metadata: PhotoMetadata,
    val folderId: String? = null,
)

class PhotoProjectRepository(private val context: Context) {
    private val rootDir: File
        get() = File(context.filesDir, "projects").apply { mkdirs() }

    suspend fun listAll(): List<SavedPhotoProject> = withContext(Dispatchers.IO) {
        val dirs = rootDir.listFiles()?.filter { it.isDirectory } ?: return@withContext emptyList()
        dirs.mapNotNull { dir -> readProject(dir) }
            .sortedByDescending { it.createdAtMillis }
    }

    suspend fun save(request: SaveProjectRequest): SavedPhotoProject = withContext(Dispatchers.IO) {
        val id = request.existingId ?: UUID.randomUUID().toString()
        val dir = File(rootDir, id).apply { mkdirs() }
        val cutoutFile = File(dir, "cutout.png")
        val renderedFile = File(dir, "rendered.jpg")
        val metaFile = File(dir, "meta.json")
        val now = System.currentTimeMillis()

        if (!cutoutFile.exists() || request.existingId == null) {
            cutoutFile.outputStream().use { out ->
                request.cutoutBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        }
        renderedFile.outputStream().use { out ->
            request.renderedBitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
        }

        val json = encodeMeta(
            id = id,
            createdAtMillis = now,
            metadata = request.metadata,
            folderId = request.folderId,
        )
        metaFile.writeText(json.toString())

        SavedPhotoProject(
            id = id,
            createdAtMillis = now,
            metadata = request.metadata,
            renderedPath = renderedFile.absolutePath,
            cutoutPath = cutoutFile.absolutePath,
            folderId = request.folderId,
        )
    }

    suspend fun moveProjects(projectIds: Set<String>, targetFolderId: String?) = withContext(Dispatchers.IO) {
        if (projectIds.isEmpty()) return@withContext
        projectIds.forEach { id ->
            val metaFile = File(File(rootDir, id), "meta.json")
            if (!metaFile.exists()) return@forEach
            runCatching {
                val json = JSONObject(metaFile.readText())
                if (targetFolderId.isNullOrBlank()) {
                    json.remove("folderId")
                } else {
                    json.put("folderId", targetFolderId)
                }
                metaFile.writeText(json.toString())
            }
        }
    }

    suspend fun clearFolderFromAll(folderId: String) = withContext(Dispatchers.IO) {
        val dirs = rootDir.listFiles()?.filter { it.isDirectory } ?: return@withContext
        dirs.forEach { dir ->
            val metaFile = File(dir, "meta.json")
            if (!metaFile.exists()) return@forEach
            runCatching {
                val json = JSONObject(metaFile.readText())
                if (json.optString("folderId", "") == folderId) {
                    json.remove("folderId")
                    metaFile.writeText(json.toString())
                }
            }
        }
    }

    suspend fun loadCutout(project: SavedPhotoProject): Bitmap? = withContext(Dispatchers.IO) {
        val file = File(project.cutoutPath)
        if (!file.exists()) return@withContext null
        BitmapFactory.decodeFile(file.absolutePath)
    }

    suspend fun delete(projectId: String) = withContext(Dispatchers.IO) {
        val dir = File(rootDir, projectId)
        if (dir.exists()) {
            dir.deleteRecursively()
        }
    }

    fun shareUriFor(project: SavedPhotoProject): Uri {
        val file = File(project.renderedPath)
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun readProject(dir: File): SavedPhotoProject? {
        val metaFile = File(dir, "meta.json")
        val renderedFile = File(dir, "rendered.jpg")
        val cutoutFile = File(dir, "cutout.png")
        if (!metaFile.exists() || !renderedFile.exists() || !cutoutFile.exists()) return null

        return runCatching {
            val json = JSONObject(metaFile.readText())
            val presetName = json.optString("preset", PresetId.BOUTIQUE_PASTEL.name)
            val formatName = json.optString("format", AspectRatioFormat.SQUARE_1_1.name)
            val enhanceName = json.optString("enhancementMode", EnhancementMode.ESTUDIO.name)
            val meta = PhotoMetadata(
                productTitle = json.optString("productTitle", ""),
                aiDescription = json.optString("aiDescription", ""),
                sizeRange = json.optString("sizeRange", "Tallas 2 al 8"),
                regularPrice = json.optString("regularPrice", ""),
                offerPrice = json.optString("offerPrice", ""),
                badgeText = json.optString("badgeText", ""),
                preset = PresetId.entries.firstOrNull { it.name == presetName }
                    ?: PresetId.BOUTIQUE_PASTEL,
                format = AspectRatioFormat.entries.firstOrNull { it.name == formatName }
                    ?: AspectRatioFormat.SQUARE_1_1,
                enhancementMode = EnhancementMode.entries.firstOrNull { it.name == enhanceName }
                    ?: EnhancementMode.ESTUDIO,
                productScale = json.optDouble("productScale", 1.0).toFloat(),
                offsetXRatio = json.optDouble("offsetXRatio", 0.0).toFloat(),
                offsetYRatio = json.optDouble("offsetYRatio", 0.0).toFloat(),
            )
            SavedPhotoProject(
                id = json.optString("id", dir.name),
                createdAtMillis = json.optLong("createdAtMillis", renderedFile.lastModified()),
                metadata = meta,
                renderedPath = renderedFile.absolutePath,
                cutoutPath = cutoutFile.absolutePath,
                folderId = json.optString("folderId", "").ifBlank { null },
            )
        }.getOrNull()
    }

    private fun encodeMeta(
        id: String,
        createdAtMillis: Long,
        metadata: PhotoMetadata,
        folderId: String?,
    ): JSONObject =
        JSONObject().apply {
            put("id", id)
            put("createdAtMillis", createdAtMillis)
            if (!folderId.isNullOrBlank()) {
                put("folderId", folderId)
            }
            put("productTitle", metadata.productTitle)
            put("aiDescription", metadata.aiDescription)
            put("sizeRange", metadata.sizeRange)
            put("regularPrice", metadata.regularPrice)
            put("offerPrice", metadata.offerPrice)
            put("badgeText", metadata.badgeText)
            put("preset", metadata.preset.name)
            put("format", metadata.format.name)
            put("enhancementMode", metadata.enhancementMode.name)
            put("productScale", metadata.productScale.toDouble())
            put("offsetXRatio", metadata.offsetXRatio.toDouble())
            put("offsetYRatio", metadata.offsetYRatio.toDouble())
        }
}

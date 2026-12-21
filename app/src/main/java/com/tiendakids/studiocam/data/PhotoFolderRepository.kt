package com.tiendakids.studiocam.data

import android.content.Context
import com.tiendakids.studiocam.domain.model.FolderCatalogRules
import com.tiendakids.studiocam.domain.model.PhotoFolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class PhotoFolderRepository(private val context: Context) {
    private val storeFile: File
        get() = File(context.filesDir, "folders.json")

    suspend fun listAll(): List<PhotoFolder> = withContext(Dispatchers.IO) {
        readFoldersLocked()
    }

    suspend fun create(rawName: String): PhotoFolder? = withContext(Dispatchers.IO) {
        val clean = FolderCatalogRules.sanitizeName(rawName)
        if (clean.isEmpty()) return@withContext null
        val current = readFoldersLocked().toMutableList()
        if (FolderCatalogRules.isDuplicateName(clean, current)) return@withContext null

        val created = PhotoFolder(
            id = UUID.randomUUID().toString(),
            name = clean,
            createdAtMillis = System.currentTimeMillis(),
        )
        current.add(created)
        writeFoldersLocked(current)
        created
    }

    suspend fun rename(folderId: String, rawName: String): Boolean = withContext(Dispatchers.IO) {
        val clean = FolderCatalogRules.sanitizeName(rawName)
        if (clean.isEmpty()) return@withContext false
        val current = readFoldersLocked()
        if (FolderCatalogRules.isDuplicateName(clean, current, ignoreFolderId = folderId)) {
            return@withContext false
        }
        val idx = current.indexOfFirst { it.id == folderId }
        if (idx < 0) return@withContext false

        val updated = current.toMutableList()
        updated[idx] = current[idx].copy(name = clean)
        writeFoldersLocked(updated)
        true
    }

    suspend fun delete(folderId: String): Boolean = withContext(Dispatchers.IO) {
        val current = readFoldersLocked()
        val filtered = current.filterNot { it.id == folderId }
        if (filtered.size == current.size) return@withContext false
        writeFoldersLocked(filtered)
        true
    }

    private fun readFoldersLocked(): List<PhotoFolder> {
        val file = storeFile
        if (!file.exists()) return emptyList()
        return runCatching {
            val array = JSONArray(file.readText())
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    val name = FolderCatalogRules.sanitizeName(obj.optString("name", ""))
                    if (id.isNotEmpty() && name.isNotEmpty()) {
                        add(
                            PhotoFolder(
                                id = id,
                                name = name,
                                createdAtMillis = obj.optLong("createdAtMillis", 0L),
                            ),
                        )
                    }
                }
            }.sortedBy { it.createdAtMillis }
        }.getOrElse { emptyList() }
    }

    private fun writeFoldersLocked(folders: List<PhotoFolder>) {
        val array = JSONArray()
        folders.forEach { folder ->
            array.put(
                JSONObject().apply {
                    put("id", folder.id)
                    put("name", folder.name)
                    put("createdAtMillis", folder.createdAtMillis)
                },
            )
        }
        val tmp = File(context.filesDir, "folders.json.tmp")
        tmp.writeText(array.toString())
        if (!tmp.renameTo(storeFile)) {
            storeFile.writeText(array.toString())
            tmp.delete()
        }
    }
}

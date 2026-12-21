package com.tiendakids.studiocam.domain.model

data class PhotoFolder(
    val id: String,
    val name: String,
    val createdAtMillis: Long,
)

sealed interface FolderFilter {
    data object All : FolderFilter
    data object Unfiled : FolderFilter
    data class Specific(val folderId: String) : FolderFilter
}

object FolderCatalogRules {
    const val MAX_NAME_LENGTH = 28
    const val MAX_SHARE_BATCH = 30

    fun sanitizeName(raw: String): String =
        raw.replace(Regex("\\s+"), " ").trim().take(MAX_NAME_LENGTH).trim()

    fun isDuplicateName(
        candidate: String,
        existing: List<PhotoFolder>,
        ignoreFolderId: String? = null,
    ): Boolean {
        val normalized = sanitizeName(candidate).lowercase()
        if (normalized.isEmpty()) return false
        return existing.any { folder ->
            folder.id != ignoreFolderId && sanitizeName(folder.name).lowercase() == normalized
        }
    }

    fun filterProjects(
        projects: List<SavedPhotoProject>,
        filter: FolderFilter,
    ): List<SavedPhotoProject> = when (filter) {
        FolderFilter.All -> projects
        FolderFilter.Unfiled -> projects.filter { it.folderId == null }
        is FolderFilter.Specific -> projects.filter { it.folderId == filter.folderId }
    }

    fun countByFolder(projects: List<SavedPhotoProject>): Map<String?, Int> {
        val counts = mutableMapOf<String?, Int>()
        projects.forEach { project ->
            counts[project.folderId] = (counts[project.folderId] ?: 0) + 1
        }
        return counts
    }
}

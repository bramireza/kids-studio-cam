package com.tiendakids.studiocam.domain.update

data class ReleaseInfo(
    val versionCode: Int,
    val versionName: String,
    val sha256: String,
    val sizeBytes: Long,
    val downloadPath: String,
)

sealed interface UpdateDecision {
    data object UpToDate : UpdateDecision
    data class UpdateAvailable(val release: ReleaseInfo) : UpdateDecision
    data class InvalidMetadata(val reason: String) : UpdateDecision
}

object UpdatePolicy {
    private val sha256Regex = Regex("^[a-fA-F0-9]{64}$")

    fun evaluate(currentVersionCode: Int, remote: ReleaseInfo): UpdateDecision {
        if (remote.versionCode <= 0) {
            return UpdateDecision.InvalidMetadata("Invalid versionCode")
        }
        if (remote.versionName.isBlank()) {
            return UpdateDecision.InvalidMetadata("Blank versionName")
        }
        if (!sha256Regex.matches(remote.sha256)) {
            return UpdateDecision.InvalidMetadata("Invalid SHA-256 format")
        }
        if (remote.downloadPath.isBlank() || !remote.downloadPath.startsWith("/")) {
            return UpdateDecision.InvalidMetadata("Invalid download path")
        }
        if (remote.versionCode <= currentVersionCode) {
            return UpdateDecision.UpToDate
        }
        return UpdateDecision.UpdateAvailable(remote)
    }
}

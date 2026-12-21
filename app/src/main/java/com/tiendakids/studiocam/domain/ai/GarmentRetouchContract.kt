package com.tiendakids.studiocam.domain.ai

import com.tiendakids.studiocam.domain.imaging.EnhancementMode
import com.tiendakids.studiocam.domain.model.AspectRatioFormat
import com.tiendakids.studiocam.domain.model.PhotoMetadata
import com.tiendakids.studiocam.domain.model.PresetId
import kotlin.math.roundToInt

data class RetouchStageSignature(
    val preset: PresetId,
    val format: AspectRatioFormat,
    val enhancementMode: EnhancementMode,
    val scaleStep: Int,
    val offsetXStep: Int,
    val offsetYStep: Int,
) {
    companion object {
        fun from(metadata: PhotoMetadata): RetouchStageSignature = RetouchStageSignature(
            preset = metadata.preset,
            format = metadata.format,
            enhancementMode = metadata.enhancementMode,
            scaleStep = (metadata.productScale * 100f).roundToInt(),
            offsetXStep = (metadata.offsetXRatio * 100f).roundToInt(),
            offsetYStep = (metadata.offsetYRatio * 100f).roundToInt(),
        )
    }
}

enum class RetouchFailureReason {
    NO_INTERNET,
    CONTENT_FLAGGED,
    DAILY_QUOTA_REACHED,
    UNAVAILABLE,
}

object RetouchResponseClassifier {
    fun classifyHttpError(httpCode: Int, responseBody: String = ""): RetouchFailureReason = when {
        httpCode == 429 || responseBody.contains("daily_quota_reached") -> RetouchFailureReason.DAILY_QUOTA_REACHED
        httpCode == 422 || responseBody.contains("content_flagged") -> RetouchFailureReason.CONTENT_FLAGGED
        else -> RetouchFailureReason.UNAVAILABLE
    }
}

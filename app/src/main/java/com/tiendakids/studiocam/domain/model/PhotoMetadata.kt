package com.tiendakids.studiocam.domain.model

import com.tiendakids.studiocam.domain.imaging.EnhancementMode

data class PhotoMetadata(
    val productTitle: String = "",
    val aiDescription: String = "",
    val sizeRange: String = "Tallas 2 al 8",
    val regularPrice: String = "",
    val offerPrice: String = "",
    val badgeText: String = "",
    val preset: PresetId = PresetId.BOUTIQUE_PASTEL,
    val format: AspectRatioFormat = AspectRatioFormat.SQUARE_1_1,
    val enhancementMode: EnhancementMode = EnhancementMode.ESTUDIO,
    val productScale: Float = 1.0f,
    val offsetXRatio: Float = 0.0f,
    val offsetYRatio: Float = 0.0f,
)

data class SavedPhotoProject(
    val id: String,
    val createdAtMillis: Long,
    val metadata: PhotoMetadata,
    val renderedPath: String,
    val cutoutPath: String,
    val folderId: String? = null,
)

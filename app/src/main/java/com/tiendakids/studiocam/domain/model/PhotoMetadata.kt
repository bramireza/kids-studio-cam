package com.tiendakids.studiocam.domain.model

data class PhotoMetadata(
    val productTitle: String = "Conjunto Algodón",
    val sizeRange: String = "Talles 2 al 8",
    val priceText: String = "",
    val badgeText: String = "",
    val preset: PresetId = PresetId.BOUTIQUE_PASTEL,
    val format: AspectRatioFormat = AspectRatioFormat.SQUARE_1_1,
    val productScale: Float = 1.0f,
    val offsetXRatio: Float = 0.0f,
    val offsetYRatio: Float = 0.0f,
)

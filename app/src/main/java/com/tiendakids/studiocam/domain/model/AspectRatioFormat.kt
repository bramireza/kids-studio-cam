package com.tiendakids.studiocam.domain.model

enum class AspectRatioFormat(
    val widthPx: Int,
    val heightPx: Int,
    val label: String,
) {
    SQUARE_1_1(widthPx = 1440, heightPx = 1440, label = "1:1 Catálogo"),
    PORTRAIT_4_5(widthPx = 1440, heightPx = 1800, label = "4:5 Instagram"),
    STORY_9_16(widthPx = 1080, heightPx = 1920, label = "9:16 WhatsApp"),
}

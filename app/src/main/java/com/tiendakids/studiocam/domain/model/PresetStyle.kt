package com.tiendakids.studiocam.domain.model

enum class PresetId {
    BOUTIQUE_PASTEL,
    LINO_MADERA,
    PROMO_WHATSAPP,
    CATALOGO_LIMPIO,
}

data class PresetPalette(
    val backgroundPrimary: Long,
    val backgroundSecondary: Long,
    val accentPrimary: Long,
    val accentSecondary: Long,
    val frameColor: Long,
    val textPrimary: Long,
    val badgeBackground: Long,
    val badgeText: Long,
    val priceBackground: Long,
    val priceText: Long,
)

data class PresetDefinition(
    val id: PresetId,
    val displayName: String,
    val defaultBadge: String,
    val palette: PresetPalette,
    val frameCornerRadiusRatio: Float,
    val doubleBorder: Boolean,
)

object PresetCatalog {
    private val presets: Map<PresetId, PresetDefinition> = linkedMapOf(
        PresetId.BOUTIQUE_PASTEL to PresetDefinition(
            id = PresetId.BOUTIQUE_PASTEL,
            displayName = "Boutique Pastel",
            defaultBadge = "",
            palette = PresetPalette(
                backgroundPrimary = 0xFFFAF6EE,
                backgroundSecondary = 0xFFF3ECE0,
                accentPrimary = 0xFFD9EAE8,
                accentSecondary = 0xFFF2DEC9,
                frameColor = 0xFFCDB9A5,
                textPrimary = 0xFF2B2623,
                badgeBackground = 0xFFF5EFE6,
                badgeText = 0xFF2B2623,
                priceBackground = 0xFFE3C6A8,
                priceText = 0xFF2B2623,
            ),
            frameCornerRadiusRatio = 0.045f,
            doubleBorder = false,
        ),
        PresetId.LINO_MADERA to PresetDefinition(
            id = PresetId.LINO_MADERA,
            displayName = "Lino & Madera",
            defaultBadge = "100% ALGODÓN",
            palette = PresetPalette(
                backgroundPrimary = 0xFFDEC9AF,
                backgroundSecondary = 0xFFEFE6D8,
                accentPrimary = 0xFFD0B697,
                accentSecondary = 0xFFF7F2EA,
                frameColor = 0xFFFFFFFF,
                textPrimary = 0xFF3A312A,
                badgeBackground = 0xEBF7F2EA,
                badgeText = 0xFF3A312A,
                priceBackground = 0xF2FAF7F2,
                priceText = 0xFF2E2620,
            ),
            frameCornerRadiusRatio = 0.0f,
            doubleBorder = true,
        ),
        PresetId.PROMO_WHATSAPP to PresetDefinition(
            id = PresetId.PROMO_WHATSAPP,
            displayName = "Promo WhatsApp",
            defaultBadge = "OFERTA",
            palette = PresetPalette(
                backgroundPrimary = 0xFFD8EFFB,
                backgroundSecondary = 0xFFD8F6E5,
                accentPrimary = 0xFFF8CB4E,
                accentSecondary = 0xFFFFFFFF,
                frameColor = 0xFFFFFFFF,
                textPrimary = 0xFF1E293B,
                badgeBackground = 0xFFF16D58,
                badgeText = 0xFFFFFFFF,
                priceBackground = 0xFFF16D58,
                priceText = 0xFFFFFFFF,
            ),
            frameCornerRadiusRatio = 0.055f,
            doubleBorder = false,
        ),
        PresetId.CATALOGO_LIMPIO to PresetDefinition(
            id = PresetId.CATALOGO_LIMPIO,
            displayName = "Catálogo Limpio",
            defaultBadge = "NUEVA TEMPORADA",
            palette = PresetPalette(
                backgroundPrimary = 0xFFFFFFFF,
                backgroundSecondary = 0xFFF6F8F8,
                accentPrimary = 0xFF6B9B9E,
                accentSecondary = 0xFFEBF2F2,
                frameColor = 0xFF84A9AC,
                textPrimary = 0xFF1F2428,
                badgeBackground = 0xFFFFFFFF,
                badgeText = 0xFF2B343B,
                priceBackground = 0xFFFFFFFF,
                priceText = 0xFF1F2428,
            ),
            frameCornerRadiusRatio = 0.0f,
            doubleBorder = false,
        ),
    )

    fun all(): List<PresetDefinition> = presets.values.toList()

    fun byId(id: PresetId): PresetDefinition =
        presets[id] ?: error("Missing preset definition for $id")
}

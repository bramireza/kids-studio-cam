package com.tiendakids.studiocam.domain.model

enum class PresetId {
    BOUTIQUE_PASTEL,
    LINO_LISO_MADERA,
    NUBE_CELESTE,
    DURAZNO_ARENA,
    MENTA_ALGODON,
    ESTUDIO_CALIDO,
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
    val centeredHeader: Boolean,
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
            centeredHeader = false,
        ),
        PresetId.LINO_LISO_MADERA to PresetDefinition(
            id = PresetId.LINO_LISO_MADERA,
            displayName = "Lino Liso & Madera",
            defaultBadge = "100% ALGODÓN",
            palette = PresetPalette(
                backgroundPrimary = 0xFFDECBB3,
                backgroundSecondary = 0xFFF5EFE6,
                accentPrimary = 0xFFD2B899,
                accentSecondary = 0xFFFBF8F2,
                frameColor = 0xFFFFFFFF,
                textPrimary = 0xFF3A312A,
                badgeBackground = 0xF0FAF6EF,
                badgeText = 0xFF3A312A,
                priceBackground = 0xF5FBF8F3,
                priceText = 0xFF2E2620,
            ),
            frameCornerRadiusRatio = 0.0f,
            doubleBorder = true,
            centeredHeader = true,
        ),
        PresetId.NUBE_CELESTE to PresetDefinition(
            id = PresetId.NUBE_CELESTE,
            displayName = "Nube Celeste",
            defaultBadge = "NUEVO INGRESO",
            palette = PresetPalette(
                backgroundPrimary = 0xFFF1F7FA,
                backgroundSecondary = 0xFFE4F0F6,
                accentPrimary = 0xFFCDE2EE,
                accentSecondary = 0xFFFAF6EE,
                frameColor = 0xFF9EBBC9,
                textPrimary = 0xFF24343D,
                badgeBackground = 0xFFFFFFFF,
                badgeText = 0xFF24343D,
                priceBackground = 0xFFC5DFEC,
                priceText = 0xFF1E2D36,
            ),
            frameCornerRadiusRatio = 0.045f,
            doubleBorder = false,
            centeredHeader = false,
        ),
        PresetId.DURAZNO_ARENA to PresetDefinition(
            id = PresetId.DURAZNO_ARENA,
            displayName = "Durazno & Arena",
            defaultBadge = "EDICIÓN TIERNA",
            palette = PresetPalette(
                backgroundPrimary = 0xFFF8F1E9,
                backgroundSecondary = 0xFFF2E6D9,
                accentPrimary = 0xFFF3D7C5,
                accentSecondary = 0xFFEADBC8,
                frameColor = 0xFFD9BCA8,
                textPrimary = 0xFF3B2C24,
                badgeBackground = 0xFFFDF8F3,
                badgeText = 0xFF3B2C24,
                priceBackground = 0xFFECC6B1,
                priceText = 0xFF34241C,
            ),
            frameCornerRadiusRatio = 0.0f,
            doubleBorder = true,
            centeredHeader = true,
        ),
        PresetId.MENTA_ALGODON to PresetDefinition(
            id = PresetId.MENTA_ALGODON,
            displayName = "Menta & Algodón",
            defaultBadge = "100% ALGODÓN",
            palette = PresetPalette(
                backgroundPrimary = 0xFFF1F6F2,
                backgroundSecondary = 0xFFE6EFE9,
                accentPrimary = 0xFFD3E4DA,
                accentSecondary = 0xFFFAF6EE,
                frameColor = 0xFF9BB5A6,
                textPrimary = 0xFF24332B,
                badgeBackground = 0xFFFFFFFF,
                badgeText = 0xFF24332B,
                priceBackground = 0xFFCCE0D4,
                priceText = 0xFF1F2D25,
            ),
            frameCornerRadiusRatio = 0.045f,
            doubleBorder = false,
            centeredHeader = false,
        ),
        PresetId.ESTUDIO_CALIDO to PresetDefinition(
            id = PresetId.ESTUDIO_CALIDO,
            displayName = "Estudio Cálido",
            defaultBadge = "NUEVA TEMPORADA",
            palette = PresetPalette(
                backgroundPrimary = 0xFFFFFFFF,
                backgroundSecondary = 0xFFF7F4EE,
                accentPrimary = 0xFF8AA8A5,
                accentSecondary = 0xFFEDF2F0,
                frameColor = 0xFFA2B8B4,
                textPrimary = 0xFF262928,
                badgeBackground = 0xFFFFFFFF,
                badgeText = 0xFF2E3534,
                priceBackground = 0xFFFFFFFF,
                priceText = 0xFF262928,
            ),
            frameCornerRadiusRatio = 0.0f,
            doubleBorder = false,
            centeredHeader = false,
        ),
    )

    fun all(): List<PresetDefinition> = presets.values.toList()

    fun byId(id: PresetId): PresetDefinition =
        presets[id] ?: error("Missing preset definition for $id")
}

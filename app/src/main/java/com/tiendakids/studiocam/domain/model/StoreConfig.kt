package com.tiendakids.studiocam.domain.model

data class StoreConfig(
    val storeName: String = "MI TIENDA",
    val storeSubtitle: String = "KIDS",
    val logoUri: String? = null,
    val defaultPreset: PresetId = PresetId.BOUTIQUE_PASTEL,
    val defaultFormat: AspectRatioFormat = AspectRatioFormat.SQUARE_1_1,
    val defaultBadge: String = "NUEVA TEMPORADA",
)

enum class StoreConfigError {
    BLANK_STORE_NAME,
    STORE_NAME_TOO_LONG,
    SUBTITLE_TOO_LONG,
    BADGE_TOO_LONG,
}

sealed interface ValidationResult {
    data object Valid : ValidationResult
    data class Invalid(val errors: List<StoreConfigError>) : ValidationResult
}

object StoreConfigValidator {
    const val MAX_NAME_LENGTH = 28
    const val MAX_SUBTITLE_LENGTH = 20
    const val MAX_BADGE_LENGTH = 24

    fun validate(config: StoreConfig): ValidationResult {
        val errors = mutableListOf<StoreConfigError>()
        val trimmedName = config.storeName.trim()

        if (trimmedName.isEmpty()) {
            errors.add(StoreConfigError.BLANK_STORE_NAME)
        }
        if (trimmedName.length > MAX_NAME_LENGTH) {
            errors.add(StoreConfigError.STORE_NAME_TOO_LONG)
        }
        if (config.storeSubtitle.trim().length > MAX_SUBTITLE_LENGTH) {
            errors.add(StoreConfigError.SUBTITLE_TOO_LONG)
        }
        if (config.defaultBadge.trim().length > MAX_BADGE_LENGTH) {
            errors.add(StoreConfigError.BADGE_TOO_LONG)
        }

        if (errors.isEmpty()) {
            return ValidationResult.Valid
        }
        return ValidationResult.Invalid(errors)
    }
}

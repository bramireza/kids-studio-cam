package com.tiendakids.studiocam.domain.level

enum class PhotoCoachStatus {
    READY,
    LOW_LIGHT,
    OVEREXPOSED,
    POINT_DOWN,
    NEEDS_LEVELING,
}

data class PhotoCoachInput(
    val levelState: FlatLayLevelState,
    val averageLuma: Float,
)

object PhotoQualityCoach {
    const val MIN_CLEAN_LUMA = 72f
    const val MAX_CLEAN_LUMA = 232f

    fun evaluate(input: PhotoCoachInput): PhotoCoachStatus {
        if (input.averageLuma < MIN_CLEAN_LUMA) {
            return PhotoCoachStatus.LOW_LIGHT
        }
        if (input.averageLuma > MAX_CLEAN_LUMA) {
            return PhotoCoachStatus.OVEREXPOSED
        }
        if (input.levelState.hint == LevelHint.NOT_POINTING_DOWN) {
            return PhotoCoachStatus.POINT_DOWN
        }
        if (!input.levelState.isLevel) {
            return PhotoCoachStatus.NEEDS_LEVELING
        }
        return PhotoCoachStatus.READY
    }
}

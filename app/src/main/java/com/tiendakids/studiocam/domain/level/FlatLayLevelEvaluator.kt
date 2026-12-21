package com.tiendakids.studiocam.domain.level

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

data class AccelerometerSample(
    val x: Float,
    val y: Float,
    val z: Float,
)

enum class LevelHint {
    LEVEL_LOCKED,
    TILT_LEFT,
    TILT_RIGHT,
    TILT_FORWARD,
    TILT_BACKWARD,
    NOT_POINTING_DOWN,
}

data class FlatLayLevelState(
    val tiltXDegrees: Float,
    val tiltYDegrees: Float,
    val isLevel: Boolean,
    val hint: LevelHint,
)

object FlatLayLevelEvaluator {
    private const val LEVEL_TOLERANCE_DEGREES = 3.5f
    private const val MIN_DOWNWARD_GRAVITY = 6.0f
    private const val RAD_TO_DEG = (180.0 / Math.PI).toFloat()

    fun evaluate(sample: AccelerometerSample): FlatLayLevelState {
        val horizontalMagnitude = sqrt(sample.x * sample.x + sample.y * sample.y)
        val absZ = abs(sample.z)

        if (absZ < MIN_DOWNWARD_GRAVITY && horizontalMagnitude > absZ) {
            return FlatLayLevelState(
                tiltXDegrees = 90f,
                tiltYDegrees = 90f,
                isLevel = false,
                hint = LevelHint.NOT_POINTING_DOWN,
            )
        }

        val denom = absZ.coerceAtLeast(0.001f)
        val tiltX = atan2(sample.x, denom) * RAD_TO_DEG
        val tiltY = atan2(sample.y, denom) * RAD_TO_DEG

        val isLevel = abs(tiltX) <= LEVEL_TOLERANCE_DEGREES &&
            abs(tiltY) <= LEVEL_TOLERANCE_DEGREES

        val hint = resolveHint(tiltX, tiltY, isLevel)
        return FlatLayLevelState(
            tiltXDegrees = tiltX,
            tiltYDegrees = tiltY,
            isLevel = isLevel,
            hint = hint,
        )
    }

    private fun resolveHint(tiltX: Float, tiltY: Float, isLevel: Boolean): LevelHint {
        if (isLevel) return LevelHint.LEVEL_LOCKED
        if (abs(tiltX) >= abs(tiltY)) {
            return if (tiltX > 0f) LevelHint.TILT_LEFT else LevelHint.TILT_RIGHT
        }
        return if (tiltY > 0f) LevelHint.TILT_FORWARD else LevelHint.TILT_BACKWARD
    }
}

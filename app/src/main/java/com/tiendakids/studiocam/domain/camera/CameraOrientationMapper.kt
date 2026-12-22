package com.tiendakids.studiocam.domain.camera

enum class CameraCaptureOrientation(
    val surfaceRotation: Int,
    val uiIconDegrees: Float,
    val isLandscape: Boolean,
) {
    // Values match android.view.Surface.ROTATION_* constants so domain stays pure JVM.
    PORTRAIT(surfaceRotation = 0, uiIconDegrees = 0f, isLandscape = false),
    LANDSCAPE_LEFT(surfaceRotation = 1, uiIconDegrees = 90f, isLandscape = true),
    PORTRAIT_UPSIDE_DOWN(surfaceRotation = 2, uiIconDegrees = 180f, isLandscape = false),
    LANDSCAPE_RIGHT(surfaceRotation = 3, uiIconDegrees = -90f, isLandscape = true),
}

enum class OrientationLockMode {
    AUTO,
    LANDSCAPE,
    PORTRAIT,
    ;

    fun next(): OrientationLockMode = when (this) {
        AUTO -> LANDSCAPE
        LANDSCAPE -> PORTRAIT
        PORTRAIT -> AUTO
    }
}

object CameraOrientationMapper {
    private const val HYSTERESIS_DEGREES = 15

    fun resolveFromSensor(
        sensorDegrees: Int,
        current: CameraCaptureOrientation,
    ): CameraCaptureOrientation {
        if (sensorDegrees < 0) return current
        val normalized = ((sensorDegrees % 360) + 360) % 360
        if (isWithinHysteresis(normalized, current)) return current

        return when (normalized) {
            in 45 until 135 -> CameraCaptureOrientation.LANDSCAPE_RIGHT
            in 135 until 225 -> CameraCaptureOrientation.PORTRAIT_UPSIDE_DOWN
            in 225 until 315 -> CameraCaptureOrientation.LANDSCAPE_LEFT
            else -> CameraCaptureOrientation.PORTRAIT
        }
    }

    fun effectiveOrientation(
        sensor: CameraCaptureOrientation,
        lockMode: OrientationLockMode,
    ): CameraCaptureOrientation = when (lockMode) {
        OrientationLockMode.AUTO -> sensor
        OrientationLockMode.PORTRAIT -> CameraCaptureOrientation.PORTRAIT
        OrientationLockMode.LANDSCAPE -> if (sensor.isLandscape) sensor else CameraCaptureOrientation.LANDSCAPE_LEFT
    }

    private fun isWithinHysteresis(deg: Int, current: CameraCaptureOrientation): Boolean = when (current) {
        CameraCaptureOrientation.PORTRAIT ->
            deg >= (315 - HYSTERESIS_DEGREES) || deg < (45 + HYSTERESIS_DEGREES)
        CameraCaptureOrientation.LANDSCAPE_RIGHT ->
            deg in (45 - HYSTERESIS_DEGREES) until (135 + HYSTERESIS_DEGREES)
        CameraCaptureOrientation.PORTRAIT_UPSIDE_DOWN ->
            deg in (135 - HYSTERESIS_DEGREES) until (225 + HYSTERESIS_DEGREES)
        CameraCaptureOrientation.LANDSCAPE_LEFT ->
            deg in (225 - HYSTERESIS_DEGREES) until (315 + HYSTERESIS_DEGREES)
    }
}

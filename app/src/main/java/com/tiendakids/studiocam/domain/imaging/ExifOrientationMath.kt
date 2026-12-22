package com.tiendakids.studiocam.domain.imaging

import kotlin.math.max
import kotlin.math.roundToInt

data class ExifTransform(
    val rotationDegrees: Int,
    val flipHorizontal: Boolean = false,
) {
    val isIdentity: Boolean get() = rotationDegrees == 0 && !flipHorizontal
}

data class ScaledDimensions(
    val width: Int,
    val height: Int,
)

object ExifOrientationMath {
    // Standard TIFF/EXIF Orientation tag (0x0112) values 1..8
    fun transformForExifTag(exifOrientation: Int): ExifTransform = when (exifOrientation) {
        2 -> ExifTransform(rotationDegrees = 0, flipHorizontal = true)
        3 -> ExifTransform(rotationDegrees = 180, flipHorizontal = false)
        4 -> ExifTransform(rotationDegrees = 180, flipHorizontal = true)
        5 -> ExifTransform(rotationDegrees = 90, flipHorizontal = true)
        6 -> ExifTransform(rotationDegrees = 90, flipHorizontal = false)
        7 -> ExifTransform(rotationDegrees = 270, flipHorizontal = true)
        8 -> ExifTransform(rotationDegrees = 270, flipHorizontal = false)
        else -> ExifTransform(rotationDegrees = 0, flipHorizontal = false)
    }

    /**
     * Picks the largest power-of-two inSampleSize that never drops the longest side
     * below [maxSidePx], avoiding harsh half-resolution jumps on 12-48 MP photos.
     */
    fun computeSafeSampleSize(width: Int, height: Int, maxSidePx: Int): Int {
        val longest = max(width, height)
        if (longest <= 0 || maxSidePx <= 0 || longest <= maxSidePx) return 1
        var sample = 1
        while (longest / (sample * 2) >= maxSidePx) {
            sample *= 2
        }
        return sample
    }

    fun computeScaledDimensions(width: Int, height: Int, maxSidePx: Int): ScaledDimensions {
        val longest = max(width, height)
        if (longest <= 0 || maxSidePx <= 0 || longest <= maxSidePx) {
            return ScaledDimensions(width.coerceAtLeast(1), height.coerceAtLeast(1))
        }
        val ratio = maxSidePx.toFloat() / longest.toFloat()
        return ScaledDimensions(
            width = (width * ratio).roundToInt().coerceAtLeast(1),
            height = (height * ratio).roundToInt().coerceAtLeast(1),
        )
    }
}

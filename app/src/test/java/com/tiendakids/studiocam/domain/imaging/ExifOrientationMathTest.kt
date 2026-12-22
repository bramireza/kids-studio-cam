package com.tiendakids.studiocam.domain.imaging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExifOrientationMathTest {
    @Test
    fun `maps standard EXIF portrait orientation tag 6 to 90 degrees upright`() {
        val transform = ExifOrientationMath.transformForExifTag(6)
        assertEquals(90, transform.rotationDegrees)
        assertFalse(transform.flipHorizontal)
        assertFalse(transform.isIdentity)
    }

    @Test
    fun `maps all EXIF orientation tags cleanly`() {
        assertTrue(ExifOrientationMath.transformForExifTag(1).isIdentity)
        assertEquals(ExifTransform(180, false), ExifOrientationMath.transformForExifTag(3))
        assertEquals(ExifTransform(270, false), ExifOrientationMath.transformForExifTag(8))
        assertEquals(ExifTransform(0, true), ExifOrientationMath.transformForExifTag(2))
        assertTrue(ExifOrientationMath.transformForExifTag(0).isIdentity)
    }

    @Test
    fun `safe sample size keeps longest side at or above target maxSidePx`() {
        // 4032px with maxSide 2400: sample=2 would drop to 2016 < 2400, so sample stays 1
        assertEquals(1, ExifOrientationMath.computeSafeSampleSize(4032, 3024, 2400))
        // 4800px with maxSide 2400: sample=2 keeps 2400px exact
        assertEquals(2, ExifOrientationMath.computeSafeSampleSize(4800, 3600, 2400))
        // 8000px with maxSide 2400: sample=2 -> 4000 (sample=4 would drop to 2000 < 2400)
        assertEquals(2, ExifOrientationMath.computeSafeSampleSize(8000, 6000, 2400))
    }

    @Test
    fun `computeScaledDimensions preserves aspect ratio cleanly`() {
        val scaled = ExifOrientationMath.computeScaledDimensions(4000, 3000, 2400)
        assertEquals(ScaledDimensions(2400, 1800), scaled)

        val untouched = ExifOrientationMath.computeScaledDimensions(1600, 1200, 2400)
        assertEquals(ScaledDimensions(1600, 1200), untouched)
    }
}

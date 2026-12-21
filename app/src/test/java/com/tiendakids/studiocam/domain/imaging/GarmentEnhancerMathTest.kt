package com.tiendakids.studiocam.domain.imaging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GarmentEnhancerMathTest {
    private fun argb(a: Int, r: Int, g: Int, b: Int): Int =
        (a shl 24) or (r shl 16) or (g shl 8) or b

    @Test
    fun `original mode keeps pixels unchanged`() {
        val pixels = intArrayOf(argb(255, 110, 100, 90), argb(0, 0, 0, 0))
        val profile = GarmentEnhancerMath.analyze(pixels, EnhancementMode.ORIGINAL)
        val out = GarmentEnhancerMath.enhancePixels(pixels, profile)
        assertEquals(pixels[0], out[0])
        assertEquals(0, out[1])
    }

    @Test
    fun `studio mode lifts dull indoor midtones cleanly`() {
        val dullPixels = IntArray(100) { argb(255, 115, 112, 108) }
        val profile = GarmentEnhancerMath.analyze(dullPixels, EnhancementMode.ESTUDIO)
        val out = GarmentEnhancerMath.enhancePixels(dullPixels, profile)

        val inR = (dullPixels[0] ushr 16) and 0xFF
        val outR = (out[0] ushr 16) and 0xFF
        assertTrue("Expected studio enhancement to brighten dull garment ($outR > $inR)", outR > inR + 15)
    }

    @Test
    fun `neutralizes warm yellow indoor cast on neutral garments`() {
        val yellowishPixels = IntArray(100) { argb(255, 150, 138, 116) }
        val profile = GarmentEnhancerMath.analyze(yellowishPixels, EnhancementMode.ESTUDIO)
        assertTrue("Expected blue gain > red gain to remove yellow cast", profile.blueGain > profile.redGain)
    }

    @Test
    fun `does not distort solid saturated garments with white balance`() {
        val solidRed = IntArray(100) { argb(255, 200, 35, 35) }
        val profile = GarmentEnhancerMath.analyze(solidRed, EnhancementMode.ESTUDIO)
        assertEquals(1.0f, profile.redGain, 0.001f)
        assertEquals(1.0f, profile.greenGain, 0.001f)
        assertEquals(1.0f, profile.blueGain, 0.001f)
    }
}

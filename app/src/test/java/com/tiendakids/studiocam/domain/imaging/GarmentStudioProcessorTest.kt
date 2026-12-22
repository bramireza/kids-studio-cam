package com.tiendakids.studiocam.domain.imaging

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class GarmentStudioProcessorTest {
    private fun argb(a: Int, r: Int, g: Int, b: Int): Int =
        (a shl 24) or (r shl 16) or (g shl 8) or b

    private fun luma(pixel: Int): Float {
        val r = (pixel ushr 16) and 0xFF
        val g = (pixel ushr 8) and 0xFF
        val b = pixel and 0xFF
        return 0.299f * r + 0.587f * g + 0.114f * b
    }

    @Test
    fun `original mode returns exact copy without altering pixels`() {
        val w = 8
        val h = 8
        val pixels = IntArray(w * h) { idx ->
            if (idx % 3 == 0) 0 else argb(255, 80 + idx, 120, 90)
        }
        val out = GarmentStudioProcessor.process(pixels, w, h, EnhancementMode.ORIGINAL)
        assertArrayEquals(pixels, out)
    }

    @Test
    fun `alpha defringing removes dark background halo from semi-transparent cutout edge`() {
        val w = 7
        val h = 7
        val pixels = IntArray(w * h) { 0 }
        // Solid bright green garment interior (rows 2..4, cols 2..4)
        for (y in 2..4) {
            for (x in 2..4) {
                pixels[y * w + x] = argb(255, 40, 200, 120)
            }
        }
        // Semi-transparent edge pixel contaminated by a dark warm table (alpha=120, dark brown)
        val edgeIdx = 1 * w + 3
        pixels[edgeIdx] = argb(120, 25, 18, 12)

        val cleaned = GarmentStudioProcessor.defringeAlphaEdges(pixels, w, h)
        val edgeOut = cleaned[edgeIdx]
        val outAlpha = (edgeOut ushr 24) and 0xFF
        val outG = (edgeOut ushr 8) and 0xFF
        val outR = (edgeOut ushr 16) and 0xFF

        assertEquals("Alpha must be preserved", 120, outAlpha)
        assertTrue("Expected edge green ($outG) pulled toward garment interior green", outG > 140)
        assertTrue("Expected edge green > red after defringing ($outG > $outR)", outG > outR + 60)
    }

    @Test
    fun `smart hdr softbox evens uneven lighting without clipping bright side`() {
        val w = 40
        val h = 24
        val pixels = IntArray(w * h) { idx ->
            val x = idx % w
            // Left half of garment in indoor shadow, right half well lit
            if (x < w / 2) argb(255, 72, 118, 92) else argb(255, 150, 215, 175)
        }

        val out = GarmentStudioProcessor.process(pixels, w, h, EnhancementMode.ESTUDIO)
        val darkIn = luma(pixels[12 * w + 6])
        val brightIn = luma(pixels[12 * w + 34])
        val darkOut = luma(out[12 * w + 6])
        val brightOut = luma(out[12 * w + 34])

        val gapBefore = brightIn - darkIn
        val gapAfter = brightOut - darkOut
        assertTrue("Expected shadow side lifted ($darkOut > $darkIn + 15)", darkOut > darkIn + 15f)
        assertTrue("Expected uneven lighting gap reduced ($gapAfter < $gapBefore)", gapAfter < gapBefore * 0.90f)
        assertTrue("Expected bright side protected from full white clipping ($brightOut < 252)", brightOut < 252f)
    }

    @Test
    fun `edge-aware smoothing reduces subtle fabric wrinkle noise while keeping logo edge sharp`() {
        val w = 24
        val h = 16
        val pixels = IntArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            // Left side: subtle wrinkle/noise pattern (+/- 8 luma) on cotton fabric
            // Right side: crisp high-contrast logo block (dark navy on bright white)
            when {
                x < 12 -> {
                    val wave = if ((x + y) % 2 == 0) 8 else -8
                    argb(255, 130 + wave, 180 + wave, 150 + wave)
                }
                x in 15..19 && y in 4..11 -> argb(255, 22, 34, 72)
                else -> argb(255, 232, 232, 232)
            }
        }

        val out = GarmentStudioProcessor.process(pixels, w, h, EnhancementMode.ESTUDIO)

        val wrinkleDiffIn = abs(luma(pixels[8 * w + 5]) - luma(pixels[8 * w + 6]))
        val wrinkleDiffOut = abs(luma(out[8 * w + 5]) - luma(out[8 * w + 6]))
        assertTrue(
            "Expected subtle fabric noise reduced ($wrinkleDiffOut < $wrinkleDiffIn)",
            wrinkleDiffOut < wrinkleDiffIn,
        )

        // Logo boundary at x=14 (white) vs x=15 (navy) must remain crisp and high-contrast
        val logoContrastOut = abs(luma(out[8 * w + 14]) - luma(out[8 * w + 15]))
        assertTrue(
            "Expected logo edge contrast preserved ($logoContrastOut > 120)",
            logoContrastOut > 120f,
        )
    }

    @Test
    fun `transparent background never creates dark halo on opaque garment boundary`() {
        val w = 24
        val h = 24
        val pixels = IntArray(w * h) { 0 }
        // Uniform light cotton square surrounded by transparent pixels
        for (y in 6..17) {
            for (x in 6..17) {
                pixels[y * w + x] = argb(255, 195, 195, 195)
            }
        }

        val out = GarmentStudioProcessor.process(pixels, w, h, EnhancementMode.ESTUDIO)
        val borderLuma = luma(out[6 * w + 12])
        val centerLuma = luma(out[12 * w + 12])

        assertTrue(
            "Expected opaque border ($borderLuma) close to center ($centerLuma) without dark halo",
            abs(borderLuma - centerLuma) < 12f,
        )
        assertEquals("Transparent pixels remain transparent", 0, out[0])
    }
}

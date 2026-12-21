package com.tiendakids.studiocam.domain.imaging

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

enum class EnhancementMode(val label: String) {
    ORIGINAL("Original"),
    SUAVE("Suave"),
    ESTUDIO("Estudio"),
    VIVO("Vivo"),
}

data class GarmentToneProfile(
    val blackPoint: Int,
    val whitePoint: Int,
    val redGain: Float,
    val greenGain: Float,
    val blueGain: Float,
    val gamma: Float,
    val vibrance: Float,
)

private data class EnhancementStrength(
    val wbBlend: Float,
    val levelBlend: Float,
    val gamma: Float,
    val vibrance: Float,
)

object GarmentEnhancerMath {
    private const val ALPHA_MIN = 32
    private const val NEUTRAL_SAT_MAX = 38
    private const val NEUTRAL_LUMA_MIN = 55
    private const val MIN_NEUTRAL_RATIO = 0.06f

    fun analyze(argbPixels: IntArray, mode: EnhancementMode): GarmentToneProfile {
        if (mode == EnhancementMode.ORIGINAL || argbPixels.isEmpty()) {
            return identityProfile()
        }

        val lumaHistogram = IntArray(256)
        var opaqueCount = 0
        var neutralCount = 0
        var neutralR = 0L
        var neutralG = 0L
        var neutralB = 0L

        for (pixel in argbPixels) {
            val alpha = (pixel ushr 24) and 0xFF
            if (alpha < ALPHA_MIN) continue
            val r = (pixel ushr 16) and 0xFF
            val g = (pixel ushr 8) and 0xFF
            val b = pixel and 0xFF
            val luma = ((r * 77 + g * 150 + b * 29) shr 8).coerceIn(0, 255)
            lumaHistogram[luma]++
            opaqueCount++

            val sat = max(r, max(g, b)) - min(r, min(g, b))
            if (sat <= NEUTRAL_SAT_MAX && luma >= NEUTRAL_LUMA_MIN) {
                neutralR += r
                neutralG += g
                neutralB += b
                neutralCount++
            }
        }

        if (opaqueCount == 0) return identityProfile()

        val strength = strengthFor(mode)
        val rawBlack = percentile(lumaHistogram, opaqueCount, 0.02f)
        val rawWhite = percentile(lumaHistogram, opaqueCount, 0.98f)
        val blackPoint = (rawBlack * strength.levelBlend).toInt().coerceIn(0, 60)
        val whitePoint = (255 - (255 - rawWhite) * strength.levelBlend).toInt().coerceIn(175, 255)

        val (rGain, gGain, bGain) = computeWhiteBalanceGains(
            neutralCount = neutralCount,
            opaqueCount = opaqueCount,
            sumR = neutralR,
            sumG = neutralG,
            sumB = neutralB,
            blend = strength.wbBlend,
        )

        return GarmentToneProfile(
            blackPoint = blackPoint,
            whitePoint = max(whitePoint, blackPoint + 80),
            redGain = rGain,
            greenGain = gGain,
            blueGain = bGain,
            gamma = strength.gamma,
            vibrance = strength.vibrance,
        )
    }

    fun enhancePixels(argbPixels: IntArray, profile: GarmentToneProfile): IntArray {
        val output = IntArray(argbPixels.size)
        val range = (profile.whitePoint - profile.blackPoint).coerceAtLeast(1).toFloat()
        val gammaLut = FloatArray(256) { idx ->
            val normalized = ((idx - profile.blackPoint) / range).coerceIn(0f, 1f)
            normalized.pow(profile.gamma) * 255f
        }

        for (i in argbPixels.indices) {
            val pixel = argbPixels[i]
            val alpha = (pixel ushr 24) and 0xFF
            if (alpha == 0) {
                output[i] = 0
                continue
            }

            var r = gammaLut[(pixel ushr 16) and 0xFF] * profile.redGain
            var g = gammaLut[(pixel ushr 8) and 0xFF] * profile.greenGain
            var b = gammaLut[pixel and 0xFF] * profile.blueGain

            if (profile.vibrance > 0f) {
                val maxCh = max(r, max(g, b))
                val minCh = min(r, min(g, b))
                val sat = if (maxCh > 1f) (maxCh - minCh) / maxCh else 0f
                val boost = 1f + profile.vibrance * (1f - sat)
                val avg = (r + g + b) / 3f
                r = avg + (r - avg) * boost
                g = avg + (g - avg) * boost
                b = avg + (b - avg) * boost
            }

            val ri = r.toInt().coerceIn(0, 255)
            val gi = g.toInt().coerceIn(0, 255)
            val bi = b.toInt().coerceIn(0, 255)
            output[i] = (alpha shl 24) or (ri shl 16) or (gi shl 8) or bi
        }
        return output
    }

    private fun computeWhiteBalanceGains(
        neutralCount: Int,
        opaqueCount: Int,
        sumR: Long,
        sumG: Long,
        sumB: Long,
        blend: Float,
    ): Triple<Float, Float, Float> {
        if (neutralCount < (opaqueCount * MIN_NEUTRAL_RATIO).toInt().coerceAtLeast(1)) {
            return Triple(1f, 1f, 1f)
        }
        val avgR = sumR.toFloat() / neutralCount
        val avgG = sumG.toFloat() / neutralCount
        val avgB = sumB.toFloat() / neutralCount
        val avgGray = (avgR + avgG + avgB) / 3f

        fun blendedGain(channelAvg: Float): Float {
            if (channelAvg < 1f) return 1f
            val raw = (avgGray / channelAvg).coerceIn(0.88f, 1.14f)
            return 1f + (raw - 1f) * blend
        }
        return Triple(blendedGain(avgR), blendedGain(avgG), blendedGain(avgB))
    }

    private fun percentile(histogram: IntArray, total: Int, fraction: Float): Int {
        val target = (total * fraction).toInt().coerceAtLeast(1)
        var acc = 0
        for (i in histogram.indices) {
            acc += histogram[i]
            if (acc >= target) return i
        }
        return 255
    }

    private fun strengthFor(mode: EnhancementMode): EnhancementStrength = when (mode) {
        EnhancementMode.ORIGINAL -> EnhancementStrength(0f, 0f, 1.0f, 0f)
        EnhancementMode.SUAVE -> EnhancementStrength(0.42f, 0.50f, 0.90f, 0.14f)
        EnhancementMode.ESTUDIO -> EnhancementStrength(0.72f, 0.78f, 0.80f, 0.25f)
        EnhancementMode.VIVO -> EnhancementStrength(0.84f, 0.90f, 0.74f, 0.36f)
    }

    private fun identityProfile() = GarmentToneProfile(
        blackPoint = 0,
        whitePoint = 255,
        redGain = 1f,
        greenGain = 1f,
        blueGain = 1f,
        gamma = 1f,
        vibrance = 0f,
    )
}

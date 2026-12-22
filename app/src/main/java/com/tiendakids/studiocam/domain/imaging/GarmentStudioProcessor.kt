package com.tiendakids.studiocam.domain.imaging

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private data class StudioPipelineParams(
    val smoothSigma: Float,
    val smoothBlend: Float,
    val shadowRecovery: Float,
    val highlightTame: Float,
    val contrastPunch: Float,
    val sharpenAmount: Float,
    val sharpenThreshold: Float,
)

object GarmentStudioProcessor {
    private const val ALPHA_MASK_THRESHOLD = 32
    private const val MAX_SHARPEN_DELTA = 26f

    fun process(
        argbPixels: IntArray,
        width: Int,
        height: Int,
        mode: EnhancementMode,
    ): IntArray {
        if (mode == EnhancementMode.ORIGINAL || width <= 0 || height <= 0 || argbPixels.size != width * height) {
            return argbPixels.copyOf()
        }

        val params = paramsFor(mode)
        val defringed = defringeAlphaEdges(argbPixels, width, height)

        val profile = GarmentEnhancerMath.analyze(defringed, mode)
        val colorEnhanced = GarmentEnhancerMath.enhancePixels(defringed, profile)
        val hdrBalanced = applyLocalSoftboxHdr(colorEnhanced, width, height, params)

        return applyDetailAndClarityPass(hdrBalanced, width, height, params)
    }

    fun defringeAlphaEdges(argbPixels: IntArray, width: Int, height: Int): IntArray =
        GarmentSpatialFilters.defringeAlphaEdges(argbPixels, width, height)

    private fun applyLocalSoftboxHdr(
        pixels: IntArray,
        width: Int,
        height: Int,
        params: StudioPipelineParams,
    ): IntArray {
        val size = width * height
        val luma = FloatArray(size)
        val mask = FloatArray(size)
        val meanLuma = extractLumaAndMask(pixels, luma, mask)
        if (meanLuma <= 0f) return pixels

        val softboxRadius = (min(width, height) / 10).coerceIn(4, 32)
        val localLuma = GarmentSpatialFilters.normalizedBoxBlur(luma, mask, width, height, softboxRadius)
        val targetMean = meanLuma.coerceIn(72f, 205f)
        val hdrY = FloatArray(size)

        for (i in 0 until size) {
            if (mask[i] == 0f) continue
            val y = luma[i]
            val local = localLuma[i].coerceAtLeast(18f)
            val gain = if (local < targetMean) {
                val shadowDeficit = ((targetMean - local) / targetMean).coerceIn(0f, 0.80f)
                val darkProtection = ((y - 16f) / 32f).coerceIn(0f, 1f)
                1f + shadowDeficit * params.shadowRecovery * darkProtection
            } else {
                val hotExcess = ((local - targetMean) / local).coerceIn(0f, 0.50f)
                1f - hotExcess * params.highlightTame
            }
            hdrY[i] = softHighlightRolloff(y * gain)
        }

        return recombineLuminance(pixels, luma, hdrY)
    }

    private fun applyDetailAndClarityPass(
        pixels: IntArray,
        width: Int,
        height: Int,
        params: StudioPipelineParams,
    ): IntArray {
        val size = width * height
        val luma = FloatArray(size)
        val mask = FloatArray(size)
        val meanLuma = extractLumaAndMask(pixels, luma, mask)
        if (meanLuma <= 0f) return pixels

        val smoothedY = GarmentSpatialFilters.edgeAwareSmooth(
            luma,
            mask,
            width,
            height,
            params.smoothSigma,
            params.smoothBlend,
        )
        val filmicY = applyFilmicContrast(smoothedY, mask, params.contrastPunch)
        val detailRadius = if (max(width, height) >= 900) 2 else 1
        val microBlurY = GarmentSpatialFilters.normalizedBoxBlur(filmicY, mask, width, height, detailRadius)
        val sharpenedY = applyDeepFusionSharpen(filmicY, microBlurY, mask, params)

        return recombineLuminance(pixels, luma, sharpenedY)
    }

    private fun extractLumaAndMask(pixels: IntArray, luma: FloatArray, mask: FloatArray): Float {
        var sumLuma = 0.0
        var count = 0
        for (i in pixels.indices) {
            val p = pixels[i]
            val alpha = (p ushr 24) and 0xFF
            if (alpha < ALPHA_MASK_THRESHOLD) continue
            val r = (p ushr 16) and 0xFF
            val g = (p ushr 8) and 0xFF
            val b = p and 0xFF
            val y = 0.299f * r + 0.587f * g + 0.114f * b
            luma[i] = y
            mask[i] = 1f
            sumLuma += y
            count++
        }
        return if (count > 0) (sumLuma / count).toFloat() else 0f
    }

    private fun softHighlightRolloff(value: Float): Float {
        if (value <= 212f) return value.coerceAtLeast(0f)
        val over = value - 212f
        return (212f + (38f * over) / (over + 38f)).coerceAtMost(250f)
    }

    private fun applyFilmicContrast(
        yArr: FloatArray,
        mask: FloatArray,
        contrastPunch: Float,
    ): FloatArray {
        val out = FloatArray(yArr.size)
        for (i in yArr.indices) {
            if (mask[i] == 0f) continue
            val rolled = softHighlightRolloff(yArr[i])
            val norm = (rolled / 255f).coerceIn(0f, 1f)
            val sCurve = norm * norm * (3f - 2f * norm)
            out[i] = ((norm + (sCurve - norm) * contrastPunch) * 255f).coerceIn(0f, 250f)
        }
        return out
    }

    private fun applyDeepFusionSharpen(
        hdrY: FloatArray,
        microBlurY: FloatArray,
        mask: FloatArray,
        params: StudioPipelineParams,
    ): FloatArray {
        val out = hdrY.copyOf()
        if (params.sharpenAmount <= 0f) return out

        for (i in hdrY.indices) {
            if (mask[i] == 0f) continue
            val detail = hdrY[i] - microBlurY[i]
            val mag = abs(detail)
            if (mag <= params.sharpenThreshold) continue

            val excess = mag - params.sharpenThreshold
            val signedBoost = (if (detail >= 0f) excess else -excess) * params.sharpenAmount
            out[i] = (hdrY[i] + signedBoost.coerceIn(-MAX_SHARPEN_DELTA, MAX_SHARPEN_DELTA))
                .coerceIn(0f, 252f)
        }
        return out
    }

    private fun recombineLuminance(
        basePixels: IntArray,
        oldY: FloatArray,
        newY: FloatArray,
    ): IntArray {
        val out = IntArray(basePixels.size)
        for (i in basePixels.indices) {
            val p = basePixels[i]
            val alpha = (p ushr 24) and 0xFF
            if (alpha < ALPHA_MASK_THRESHOLD) {
                out[i] = p
                continue
            }
            val r = ((p ushr 16) and 0xFF).toFloat()
            val g = ((p ushr 8) and 0xFF).toFloat()
            val b = (p and 0xFF).toFloat()
            val baseY = oldY[i]
            val targetY = newY[i]

            val (nr, ng, nb) = if (baseY > 4f) {
                val scale = (targetY / baseY).coerceIn(0.60f, 1.65f)
                softPreserveHue(r * scale, g * scale, b * scale, targetY)
            } else {
                val delta = targetY - baseY
                Triple(r + delta, g + delta, b + delta)
            }

            val ri = nr.toInt().coerceIn(0, 255)
            val gi = ng.toInt().coerceIn(0, 255)
            val bi = nb.toInt().coerceIn(0, 255)
            out[i] = (alpha shl 24) or (ri shl 16) or (gi shl 8) or bi
        }
        return out
    }

    private fun softPreserveHue(r: Float, g: Float, b: Float, targetY: Float): Triple<Float, Float, Float> {
        val peak = max(r, max(g, b))
        if (peak <= 255f) return Triple(r, g, b)
        val t = ((peak - 255f) / (peak - targetY).coerceAtLeast(1f)).coerceIn(0f, 1f)
        return Triple(
            r + (targetY - r) * t,
            g + (targetY - g) * t,
            b + (targetY - b) * t,
        )
    }

    private fun paramsFor(mode: EnhancementMode): StudioPipelineParams = when (mode) {
        EnhancementMode.ORIGINAL -> StudioPipelineParams(0f, 0f, 0f, 0f, 0f, 0f, 0f)
        EnhancementMode.SUAVE -> StudioPipelineParams(
            smoothSigma = 16f,
            smoothBlend = 0.35f,
            shadowRecovery = 0.55f,
            highlightTame = 0.22f,
            contrastPunch = 0.12f,
            sharpenAmount = 0.38f,
            sharpenThreshold = 4.5f,
        )
        EnhancementMode.ESTUDIO -> StudioPipelineParams(
            smoothSigma = 22f,
            smoothBlend = 0.55f,
            shadowRecovery = 0.90f,
            highlightTame = 0.35f,
            contrastPunch = 0.18f,
            sharpenAmount = 0.60f,
            sharpenThreshold = 4.0f,
        )
        EnhancementMode.VIVO -> StudioPipelineParams(
            smoothSigma = 24f,
            smoothBlend = 0.58f,
            shadowRecovery = 1.00f,
            highlightTame = 0.38f,
            contrastPunch = 0.24f,
            sharpenAmount = 0.72f,
            sharpenThreshold = 3.5f,
        )
    }
}

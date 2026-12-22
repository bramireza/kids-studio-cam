package com.tiendakids.studiocam.domain.imaging

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

internal object GarmentSpatialFilters {
    private const val EDGE_ALPHA_MAX = 224
    private const val SOLID_ALPHA_PASS_ONE = 230
    private const val SOLID_ALPHA_PASS_TWO = 180

    fun defringeAlphaEdges(argbPixels: IntArray, width: Int, height: Int): IntArray {
        if (width <= 2 || height <= 2 || argbPixels.size != width * height) {
            return argbPixels.copyOf()
        }
        val firstPass = defringePass(argbPixels, width, height, SOLID_ALPHA_PASS_ONE)
        return defringePass(firstPass, width, height, SOLID_ALPHA_PASS_TWO)
    }

    fun edgeAwareSmooth(
        luma: FloatArray,
        mask: FloatArray,
        width: Int,
        height: Int,
        sigma: Float,
        blend: Float,
    ): FloatArray {
        if (blend <= 0f || sigma <= 0f) return luma.copyOf()
        val twoSigmaSq = 2f * sigma * sigma
        val rangeLut = FloatArray(256) { diff -> exp(-(diff * diff) / twoSigmaSq) }
        val out = luma.copyOf()

        for (y in 0 until height) {
            val yStart = max(0, y - 1)
            val yEnd = min(height - 1, y + 1)
            val rowOffset = y * width
            for (x in 0 until width) {
                val idx = rowOffset + x
                if (mask[idx] == 0f) continue
                val centerY = luma[idx]
                val filtered = bilateralPixel(luma, mask, width, x, yStart, yEnd, centerY, rangeLut)
                out[idx] = centerY + (filtered - centerY) * blend
            }
        }
        return out
    }

    fun normalizedBoxBlur(
        values: FloatArray,
        mask: FloatArray,
        width: Int,
        height: Int,
        radius: Int,
    ): FloatArray {
        val size = width * height
        val hVal = FloatArray(size)
        val hMask = FloatArray(size)
        blurHorizontal(values, mask, hVal, hMask, width, height, radius)

        val out = FloatArray(size)
        blurVerticalNormalized(hVal, hMask, values, out, width, height, radius)
        return out
    }

    private fun defringePass(src: IntArray, width: Int, height: Int, minNeighborAlpha: Int): IntArray {
        val out = src.copyOf()
        for (y in 0 until height) {
            val yStart = max(0, y - 1)
            val yEnd = min(height - 1, y + 1)
            val rowOffset = y * width
            for (x in 0 until width) {
                val idx = rowOffset + x
                val alpha = (src[idx] ushr 24) and 0xFF
                if (alpha == 0 || alpha > EDGE_ALPHA_MAX) continue

                val avgColor = averageSolidNeighbors(src, width, x, yStart, yEnd, minNeighborAlpha)
                if (avgColor != -1) {
                    out[idx] = (alpha shl 24) or avgColor
                }
            }
        }
        return out
    }

    private fun averageSolidNeighbors(
        src: IntArray,
        width: Int,
        x: Int,
        yStart: Int,
        yEnd: Int,
        minNeighborAlpha: Int,
    ): Int {
        val xStart = max(0, x - 1)
        val xEnd = min(width - 1, x + 1)
        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        var sumW = 0L

        for (ny in yStart..yEnd) {
            val row = ny * width
            for (nx in xStart..xEnd) {
                val p = src[row + nx]
                val a = (p ushr 24) and 0xFF
                if (a < minNeighborAlpha) continue
                sumR += ((p ushr 16) and 0xFF) * a
                sumG += ((p ushr 8) and 0xFF) * a
                sumB += (p and 0xFF) * a
                sumW += a
            }
        }
        if (sumW == 0L) return -1
        val r = (sumR / sumW).toInt().coerceIn(0, 255)
        val g = (sumG / sumW).toInt().coerceIn(0, 255)
        val b = (sumB / sumW).toInt().coerceIn(0, 255)
        return (r shl 16) or (g shl 8) or b
    }

    private fun bilateralPixel(
        luma: FloatArray,
        mask: FloatArray,
        width: Int,
        x: Int,
        yStart: Int,
        yEnd: Int,
        centerY: Float,
        rangeLut: FloatArray,
    ): Float {
        val xStart = max(0, x - 1)
        val xEnd = min(width - 1, x + 1)
        var weightedSum = 0f
        var weightTotal = 0f

        for (ny in yStart..yEnd) {
            val row = ny * width
            for (nx in xStart..xEnd) {
                val nIdx = row + nx
                if (mask[nIdx] == 0f) continue
                val nyVal = luma[nIdx]
                val diffIdx = abs(nyVal - centerY).toInt().coerceIn(0, 255)
                val w = rangeLut[diffIdx]
                weightedSum += nyVal * w
                weightTotal += w
            }
        }
        return if (weightTotal > 0f) weightedSum / weightTotal else centerY
    }

    private fun blurHorizontal(
        values: FloatArray,
        mask: FloatArray,
        dstVal: FloatArray,
        dstMask: FloatArray,
        width: Int,
        height: Int,
        radius: Int,
    ) {
        val prefixVal = FloatArray(width + 1)
        val prefixMask = FloatArray(width + 1)
        for (y in 0 until height) {
            val row = y * width
            prefixVal[0] = 0f
            prefixMask[0] = 0f
            for (x in 0 until width) {
                val m = mask[row + x]
                prefixVal[x + 1] = prefixVal[x] + values[row + x] * m
                prefixMask[x + 1] = prefixMask[x] + m
            }
            for (x in 0 until width) {
                val left = max(0, x - radius)
                val right = min(width - 1, x + radius)
                dstVal[row + x] = prefixVal[right + 1] - prefixVal[left]
                dstMask[row + x] = prefixMask[right + 1] - prefixMask[left]
            }
        }
    }

    private fun blurVerticalNormalized(
        hVal: FloatArray,
        hMask: FloatArray,
        fallback: FloatArray,
        out: FloatArray,
        width: Int,
        height: Int,
        radius: Int,
    ) {
        val prefixVal = FloatArray(height + 1)
        val prefixMask = FloatArray(height + 1)
        for (x in 0 until width) {
            prefixVal[0] = 0f
            prefixMask[0] = 0f
            for (y in 0 until height) {
                val idx = y * width + x
                prefixVal[y + 1] = prefixVal[y] + hVal[idx]
                prefixMask[y + 1] = prefixMask[y] + hMask[idx]
            }
            for (y in 0 until height) {
                val top = max(0, y - radius)
                val bottom = min(height - 1, y + radius)
                val idx = y * width + x
                val w = prefixMask[bottom + 1] - prefixMask[top]
                out[idx] = if (w > 1e-4f) (prefixVal[bottom + 1] - prefixVal[top]) / w else fallback[idx]
            }
        }
    }
}

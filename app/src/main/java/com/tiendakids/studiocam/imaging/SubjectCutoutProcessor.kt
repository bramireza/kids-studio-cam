package com.tiendakids.studiocam.imaging

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class CutoutResult(
    val cutoutBitmap: Bitmap,
    val subjectBounds: Rect,
)

class SubjectCutoutProcessor {
    private val segmenter = SubjectSegmentation.getClient(
        SubjectSegmenterOptions.Builder()
            .enableForegroundBitmap()
            .build(),
    )

    suspend fun extractGarment(sourceBitmap: Bitmap): CutoutResult = withContext(Dispatchers.Default) {
        val inputImage = InputImage.fromBitmap(sourceBitmap, 0)
        val result = segmenter.process(inputImage).await()
        val foreground = result.foregroundBitmap
            ?: throw IllegalStateException("ML Kit did not return a foreground bitmap")

        val tightBounds = computeOpaqueBounds(foreground)
        val cropped = Bitmap.createBitmap(
            foreground,
            tightBounds.left,
            tightBounds.top,
            tightBounds.width(),
            tightBounds.height(),
        )
        CutoutResult(cutoutBitmap = cropped, subjectBounds = tightBounds)
    }

    fun close() {
        segmenter.close()
    }

    private fun computeOpaqueBounds(bitmap: Bitmap): Rect {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        var minX = width
        var minY = height
        var maxX = -1
        var maxY = -1

        for (y in 0 until height) {
            val rowOffset = y * width
            for (x in 0 until width) {
                val alpha = (pixels[rowOffset + x] ushr 24) and 0xFF
                if (alpha <= ALPHA_THRESHOLD) continue
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                if (y > maxY) maxY = y
            }
        }

        if (maxX < minX || maxY < minY) {
            return Rect(0, 0, width, height)
        }
        return Rect(minX, minY, maxX + 1, maxY + 1)
    }

    private companion object {
        const val ALPHA_THRESHOLD = 24
    }
}

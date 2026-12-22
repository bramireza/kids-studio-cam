package com.tiendakids.studiocam.imaging

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import com.tiendakids.studiocam.domain.imaging.ExifOrientationMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object GalleryBitmapLoader {
    const val DEFAULT_MAX_SIDE_PX = 2400

    suspend fun loadUpright(
        context: Context,
        uri: Uri,
        maxSidePx: Int = DEFAULT_MAX_SIDE_PX,
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            decodeWithImageDecoder(context, uri, maxSidePx)
        } else {
            decodeWithExifFallback(context, uri, maxSidePx)
        }
    }

    private fun decodeWithImageDecoder(context: Context, uri: Uri, maxSidePx: Int): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        return runCatching {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                // Software allocator is required so downstream getPixels() and ML Kit can read pixels directly
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
                val target = ExifOrientationMath.computeScaledDimensions(
                    width = info.size.width,
                    height = info.size.height,
                    maxSidePx = maxSidePx,
                )
                if (target.width != info.size.width || target.height != info.size.height) {
                    decoder.setTargetSize(target.width, target.height)
                }
            }
        }.getOrNull()
    }

    private fun decodeWithExifFallback(context: Context, uri: Uri, maxSidePx: Int): Bitmap? = runCatching {
        val resolver = context.contentResolver
        val exifTag = resolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } ?: ExifInterface.ORIENTATION_NORMAL

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val sample = ExifOrientationMath.computeSafeSampleSize(bounds.outWidth, bounds.outHeight, maxSidePx)
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(
                stream,
                null,
                BitmapFactory.Options().apply { inSampleSize = sample },
            )
        } ?: return@runCatching null

        val oriented = applyExifTransform(decoded, exifTag)
        scaleDownIfNeeded(oriented, maxSidePx)
    }.getOrNull()

    private fun applyExifTransform(bitmap: Bitmap, exifTag: Int): Bitmap {
        val transform = ExifOrientationMath.transformForExifTag(exifTag)
        if (transform.isIdentity) return bitmap

        val matrix = Matrix()
        if (transform.flipHorizontal) {
            matrix.postScale(-1f, 1f)
        }
        if (transform.rotationDegrees != 0) {
            matrix.postRotate(transform.rotationDegrees.toFloat())
        }
        val transformed = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (transformed !== bitmap) bitmap.recycle()
        return transformed
    }

    fun scaleDownIfNeeded(bitmap: Bitmap, maxSidePx: Int): Bitmap {
        val target = ExifOrientationMath.computeScaledDimensions(bitmap.width, bitmap.height, maxSidePx)
        if (target.width == bitmap.width && target.height == bitmap.height) return bitmap
        val scaled = Bitmap.createScaledBitmap(bitmap, target.width, target.height, true)
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }
}

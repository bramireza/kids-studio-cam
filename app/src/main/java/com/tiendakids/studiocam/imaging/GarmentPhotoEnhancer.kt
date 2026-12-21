package com.tiendakids.studiocam.imaging

import android.graphics.Bitmap
import com.tiendakids.studiocam.domain.imaging.EnhancementMode
import com.tiendakids.studiocam.domain.imaging.GarmentEnhancerMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class GarmentPhotoEnhancer {
    suspend fun enhance(cutoutBitmap: Bitmap, mode: EnhancementMode): Bitmap =
        withContext(Dispatchers.Default) {
            if (mode == EnhancementMode.ORIGINAL) {
                return@withContext cutoutBitmap
            }
            val w = cutoutBitmap.width
            val h = cutoutBitmap.height
            val pixels = IntArray(w * h)
            cutoutBitmap.getPixels(pixels, 0, w, 0, 0, w, h)

            val profile = GarmentEnhancerMath.analyze(pixels, mode)
            val enhanced = GarmentEnhancerMath.enhancePixels(pixels, profile)

            val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            result.setPixels(enhanced, 0, w, 0, 0, w, h)
            result
        }
}

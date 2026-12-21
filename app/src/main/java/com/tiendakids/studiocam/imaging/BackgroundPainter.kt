package com.tiendakids.studiocam.imaging

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import androidx.annotation.DrawableRes
import com.tiendakids.studiocam.R
import com.tiendakids.studiocam.domain.layout.RectFModel
import com.tiendakids.studiocam.domain.model.PresetDefinition
import com.tiendakids.studiocam.domain.model.PresetId

internal data class FrameDrawRequest(
    val preset: PresetDefinition,
    val frameRect: RectFModel,
)

internal object BackgroundPainter {
    private val cache = mutableMapOf<PresetId, Bitmap>()

    @DrawableRes
    fun drawableFor(presetId: PresetId): Int = when (presetId) {
        PresetId.BOUTIQUE_PASTEL -> R.drawable.bg_boutique_pastel
        PresetId.LINO_LISO_MADERA -> R.drawable.bg_lino_liso_madera
        PresetId.SOL_MANTEQUILLA -> R.drawable.bg_sol_mantequilla
        PresetId.LAVANDA_SUENO -> R.drawable.bg_lavanda_sueno
        PresetId.FRESA_CREMA -> R.drawable.bg_fresa_crema
        PresetId.ARCOIRIS_BOHO -> R.drawable.bg_arcoiris_boho
        PresetId.VICHY_PASTEL -> R.drawable.bg_vichy_pastel
        PresetId.CORAL_MENTA -> R.drawable.bg_coral_menta
        PresetId.NUBE_CELESTE -> R.drawable.bg_nube_celeste
        PresetId.DURAZNO_ARENA -> R.drawable.bg_durazno_arena
        PresetId.MENTA_ALGODON -> R.drawable.bg_menta_algodon
        PresetId.ESTUDIO_CALIDO -> R.drawable.bg_estudio_calido
    }

    fun drawBackground(canvas: Canvas, context: Context, preset: PresetDefinition) {
        val bitmap = synchronized(cache) {
            cache.getOrPut(preset.id) {
                BitmapFactory.decodeResource(context.resources, drawableFor(preset.id))
            }
        }
        drawCenterCropped(canvas, bitmap)
    }

    fun drawFrame(canvas: Canvas, request: FrameDrawRequest) {
        if (request.preset.id == PresetId.VICHY_PASTEL) return

        val frameRect = request.frameRect
        val preset = request.preset
        val rect = RectF(frameRect.left, frameRect.top, frameRect.right, frameRect.bottom)
        val radius = minOf(canvas.width, canvas.height) * preset.frameCornerRadiusRatio

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = preset.palette.frameColor.toInt()
            strokeWidth = canvas.width * 0.0036f
        }
        canvas.drawRoundRect(rect, radius, radius, strokePaint)

        if (!preset.doubleBorder) return

        val inset = canvas.width * 0.013f
        val innerRect = RectF(
            rect.left + inset,
            rect.top + inset,
            rect.right - inset,
            rect.bottom - inset,
        )
        strokePaint.strokeWidth = canvas.width * 0.0020f
        canvas.drawRoundRect(innerRect, radius, radius, strokePaint)
    }

    private fun drawCenterCropped(canvas: Canvas, bitmap: Bitmap) {
        val srcW = bitmap.width.toFloat()
        val srcH = bitmap.height.toFloat()
        val dstW = canvas.width.toFloat()
        val dstH = canvas.height.toFloat()
        val scale = maxOf(dstW / srcW, dstH / srcH)
        val cropW = (dstW / scale).toInt().coerceAtMost(bitmap.width)
        val cropH = (dstH / scale).toInt().coerceAtMost(bitmap.height)
        val left = ((bitmap.width - cropW) / 2).coerceAtLeast(0)
        val top = ((bitmap.height - cropH) / 2).coerceAtLeast(0)

        val srcRect = Rect(left, top, left + cropW, top + cropH)
        val dstRect = RectF(0f, 0f, dstW, dstH)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(bitmap, srcRect, dstRect, paint)
    }
}

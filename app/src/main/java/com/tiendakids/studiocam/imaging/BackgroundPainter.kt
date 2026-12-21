package com.tiendakids.studiocam.imaging

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.util.LruCache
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
    private val cache = LruCache<PresetId, Bitmap>(8)

    @DrawableRes
    fun drawableFor(presetId: PresetId): Int = when (presetId) {
        PresetId.ROSA_MADERA -> R.drawable.bg_rosa_madera
        PresetId.SOL_MARGARITAS -> R.drawable.bg_sol_margaritas
        PresetId.LILA_ESTUDIO -> R.drawable.bg_lila_estudio
        PresetId.CIELO_TURQUESA -> R.drawable.bg_cielo_turquesa
        PresetId.CORAL_DURAZNO -> R.drawable.bg_coral_durazno
        PresetId.TERRAZZO_PASTEL -> R.drawable.bg_terrazzo_pastel
        PresetId.MENTA_MADERA -> R.drawable.bg_menta_madera
        PresetId.CORAL_SOLAR -> R.drawable.bg_coral_solar
        PresetId.JARDIN_PASTEL -> R.drawable.bg_jardin_pastel
        PresetId.LILA_MADERA -> R.drawable.bg_lila_madera
        PresetId.ACUARELA_ARCOIRIS -> R.drawable.bg_acuarela_arcoiris
        PresetId.ATARDECER_PASTEL -> R.drawable.bg_atardecer_pastel
        PresetId.BOUTIQUE_PASTEL -> R.drawable.bg_boutique_pastel
        PresetId.LINO_LISO_MADERA -> R.drawable.bg_lino_liso_madera
        PresetId.NUBE_CELESTE -> R.drawable.bg_nube_celeste
        PresetId.DURAZNO_ARENA -> R.drawable.bg_durazno_arena
        PresetId.NAV_PINO_MADERA -> R.drawable.bg_nav_pino_madera
        PresetId.NAV_ROJO_FESTIVO -> R.drawable.bg_nav_rojo_festivo
        PresetId.NAV_NIEVE_BLANCA -> R.drawable.bg_nav_nieve_blanca
        PresetId.NAV_GALLETA_CANELA -> R.drawable.bg_nav_galleta_canela
        PresetId.NAV_BOSQUE_DORADO -> R.drawable.bg_nav_bosque_dorado
        PresetId.NAV_PASTEL -> R.drawable.bg_nav_pastel
        PresetId.NY_DORADO_CREMA -> R.drawable.bg_ny_dorado_crema
        PresetId.NY_NOCHE_DORADA -> R.drawable.bg_ny_noche_dorada
        PresetId.NY_CHAMPAGNE_PERLA -> R.drawable.bg_ny_champagne_perla
        PresetId.NY_BLANCO_PLATA -> R.drawable.bg_ny_blanco_plata
        PresetId.NY_AMARILLO_SUERTE -> R.drawable.bg_ny_amarillo_suerte
        PresetId.NY_FIESTA_BRILLO -> R.drawable.bg_ny_fiesta_brillo
    }

    fun drawBackground(canvas: Canvas, context: Context, preset: PresetDefinition) {
        val bitmap = synchronized(cache) {
            cache.get(preset.id) ?: BitmapFactory.decodeResource(
                context.resources,
                drawableFor(preset.id),
            ).also { cache.put(preset.id, it) }
        }
        drawCenterCropped(canvas, bitmap)
    }

    fun drawFrame(canvas: Canvas, request: FrameDrawRequest) {
        val preset = request.preset
        if (preset.hasEmbeddedCardFrame) return

        val frameRect = request.frameRect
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

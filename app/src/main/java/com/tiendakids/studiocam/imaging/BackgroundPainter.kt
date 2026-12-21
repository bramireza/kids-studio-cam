package com.tiendakids.studiocam.imaging

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.tiendakids.studiocam.domain.layout.RectFModel
import com.tiendakids.studiocam.domain.model.PresetDefinition
import com.tiendakids.studiocam.domain.model.PresetId

internal data class FrameDrawRequest(
    val preset: PresetDefinition,
    val frameRect: RectFModel,
)

private data class PromoCardSpec(
    val preset: PresetDefinition,
    val rect: RectF,
    val radius: Float,
)

internal object BackgroundPainter {
    fun drawBackground(canvas: Canvas, preset: PresetDefinition) {
        when (preset.id) {
            PresetId.BOUTIQUE_PASTEL -> drawBoutiquePastel(canvas, preset)
            PresetId.LINO_MADERA -> drawLinoMadera(canvas, preset)
            PresetId.PROMO_WHATSAPP -> drawPromoWhatsapp(canvas, preset)
            PresetId.CATALOGO_LIMPIO -> drawCatalogoLimpio(canvas, preset)
        }
    }

    fun drawFrame(canvas: Canvas, request: FrameDrawRequest) {
        val frameRect = request.frameRect
        val preset = request.preset
        val rect = RectF(frameRect.left, frameRect.top, frameRect.right, frameRect.bottom)
        val radius = minOf(canvas.width, canvas.height) * preset.frameCornerRadiusRatio

        if (preset.id == PresetId.PROMO_WHATSAPP) {
            drawPromoCard(canvas, PromoCardSpec(preset, rect, radius))
            return
        }

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = preset.palette.frameColor.toInt()
            strokeWidth = canvas.width * 0.0035f
        }
        canvas.drawRoundRect(rect, radius, radius, strokePaint)

        if (preset.doubleBorder) {
            val inset = canvas.width * 0.012f
            val innerRect = RectF(
                rect.left + inset,
                rect.top + inset,
                rect.right - inset,
                rect.bottom - inset,
            )
            strokePaint.strokeWidth = canvas.width * 0.002f
            canvas.drawRect(innerRect, strokePaint)
        }
    }

    private fun drawBoutiquePastel(canvas: Canvas, preset: PresetDefinition) {
        val w = canvas.width.toFloat()
        val h = canvas.height.toFloat()
        canvas.drawColor(preset.palette.backgroundPrimary.toInt())

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = preset.palette.accentPrimary.toInt()
        canvas.drawRoundRect(RectF(w * 0.56f, h * 0.14f, w * 0.88f, h * 0.52f), w * 0.16f, w * 0.16f, paint)
        canvas.drawRoundRect(RectF(-w * 0.04f, h * 0.68f, w * 0.24f, h * 1.04f), w * 0.14f, w * 0.14f, paint)

        paint.color = preset.palette.accentSecondary.toInt()
        canvas.drawRoundRect(RectF(w * 0.16f, h * 0.54f, w * 0.50f, h * 0.90f), w * 0.16f, w * 0.16f, paint)
        canvas.drawCircle(w * 0.84f, h * 0.14f, w * 0.14f, paint)
    }

    private fun drawLinoMadera(canvas: Canvas, preset: PresetDefinition) {
        val w = canvas.width.toFloat()
        val h = canvas.height.toFloat()
        val woodPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                w,
                h,
                preset.palette.backgroundPrimary.toInt(),
                preset.palette.accentPrimary.toInt(),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w, h, woodPaint)

        val linenPath = Path().apply {
            moveTo(0f, 0f)
            lineTo(w * 0.90f, 0f)
            lineTo(w * 0.42f, h)
            lineTo(0f, h)
            close()
        }
        val linenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = preset.palette.backgroundSecondary.toInt()
            setShadowLayer(w * 0.025f, w * 0.01f, w * 0.01f, 0x293A312A)
        }
        canvas.drawPath(linenPath, linenPaint)

        val sunBeam = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26FFFFFF }
        val beamPath = Path().apply {
            moveTo(w * 0.18f, 0f)
            lineTo(w * 0.42f, 0f)
            lineTo(0f, h * 0.48f)
            lineTo(0f, h * 0.24f)
            close()
        }
        canvas.drawPath(beamPath, sunBeam)
    }

    private fun drawPromoWhatsapp(canvas: Canvas, preset: PresetDefinition) {
        val w = canvas.width.toFloat()
        val h = canvas.height.toFloat()
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                w,
                h,
                preset.palette.backgroundPrimary.toInt(),
                preset.palette.backgroundSecondary.toInt(),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w, h, bgPaint)
    }

    private fun drawPromoCard(canvas: Canvas, spec: PromoCardSpec) {
        val offset = canvas.width * 0.014f
        val rect = spec.rect
        val accentRect = RectF(
            rect.left - offset,
            rect.top + offset * 0.5f,
            rect.right - offset * 0.6f,
            rect.bottom - offset * 0.5f,
        )
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.preset.palette.accentPrimary.toInt()
        }
        canvas.drawRoundRect(accentRect, spec.radius, spec.radius, accentPaint)

        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left,
                rect.top,
                rect.left,
                rect.bottom,
                0xFFEBF7FE.toInt(),
                0xFFF5FDF9.toInt(),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(rect, spec.radius, spec.radius, cardFill)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = spec.preset.palette.frameColor.toInt()
            strokeWidth = canvas.width * 0.012f
        }
        canvas.drawRoundRect(rect, spec.radius, spec.radius, borderPaint)
    }

    private fun drawCatalogoLimpio(canvas: Canvas, preset: PresetDefinition) {
        val w = canvas.width.toFloat()
        val h = canvas.height.toFloat()
        val radial = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.5f,
                h * 0.48f,
                maxOf(w, h) * 0.65f,
                preset.palette.backgroundPrimary.toInt(),
                preset.palette.backgroundSecondary.toInt(),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w, h, radial)
    }
}

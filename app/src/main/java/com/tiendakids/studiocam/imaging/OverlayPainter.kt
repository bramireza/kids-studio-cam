package com.tiendakids.studiocam.imaging

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.tiendakids.studiocam.domain.layout.CompositionLayout
import com.tiendakids.studiocam.domain.model.PhotoMetadata
import com.tiendakids.studiocam.domain.model.PresetDefinition
import com.tiendakids.studiocam.domain.model.PresetId
import com.tiendakids.studiocam.domain.model.StoreConfig

internal data class OverlayContext(
    val preset: PresetDefinition,
    val config: StoreConfig,
    val metadata: PhotoMetadata,
    val layout: CompositionLayout,
    val logoBitmap: Bitmap?,
)

private data class PillDrawSpec(
    val text: String,
    val centerX: Float,
    val centerY: Float,
    val height: Float,
    val bgColor: Int,
    val textColor: Int,
    val textSize: Float,
    val cornerRadius: Float,
)

internal object OverlayPainter {
    fun drawOverlays(canvas: Canvas, ctx: OverlayContext) {
        drawHeader(canvas, ctx)
        drawBadge(canvas, ctx)
        drawFooter(canvas, ctx)
    }

    private fun drawHeader(canvas: Canvas, ctx: OverlayContext) {
        val w = canvas.width.toFloat()
        val frame = ctx.layout.frameRect
        val isCentered = ctx.preset.id == PresetId.LINO_MADERA

        val logo = ctx.logoBitmap
        if (logo != null) {
            val targetH = w * 0.085f
            val targetW = targetH * (logo.width.toFloat() / logo.height.toFloat().coerceAtLeast(1f))
            val left = if (isCentered) (w - targetW) / 2f else frame.left + w * 0.045f
            val top = frame.top + w * 0.035f
            canvas.drawBitmap(logo, null, RectF(left, top, left + targetW, top + targetH), null)
            return
        }

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isCentered) 0xFFFFFFFF.toInt() else ctx.preset.palette.textPrimary.toInt()
            textSize = w * if (isCentered) 0.042f else 0.030f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = if (isCentered) Paint.Align.CENTER else Paint.Align.LEFT
        }
        val x = if (isCentered) w * 0.5f else frame.left + w * 0.045f
        val y = frame.top + w * 0.075f
        val headerText = if (isCentered && ctx.config.storeSubtitle.isNotBlank()) {
            "${ctx.config.storeName} ${ctx.config.storeSubtitle}".uppercase()
        } else {
            ctx.config.storeName.uppercase()
        }
        canvas.drawText(headerText, x, y, namePaint)

        if (!isCentered && ctx.config.storeSubtitle.isNotBlank()) {
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ctx.preset.palette.textPrimary.toInt()
                textSize = w * 0.046f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText(ctx.config.storeSubtitle.uppercase(), x, y + w * 0.048f, subPaint)
        }
    }

    private fun drawBadge(canvas: Canvas, ctx: OverlayContext) {
        val badgeText = ctx.metadata.badgeText.ifBlank { ctx.preset.defaultBadge }.trim()
        if (badgeText.isEmpty()) return

        val w = canvas.width.toFloat()
        val frame = ctx.layout.frameRect
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ctx.preset.palette.badgeText.toInt()
            textSize = w * 0.025f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val pillH = w * 0.056f
        val pillW = textPaint.measureText(badgeText) + w * 0.064f

        val centerX = when (ctx.preset.id) {
            PresetId.PROMO_WHATSAPP -> frame.right - pillW * 0.5f - w * 0.02f
            PresetId.LINO_MADERA -> w * 0.5f
            else -> w * 0.56f
        }
        val topY = when (ctx.preset.id) {
            PresetId.PROMO_WHATSAPP -> frame.top + w * 0.10f
            PresetId.LINO_MADERA -> frame.top + w * 0.105f
            else -> frame.top + w * 0.045f
        }
        val pillRect = RectF(centerX - pillW / 2f, topY, centerX + pillW / 2f, topY + pillH)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ctx.preset.palette.badgeBackground.toInt()
        }
        val corner = if (ctx.preset.id == PresetId.PROMO_WHATSAPP) w * 0.012f else pillH / 2f
        canvas.drawRoundRect(pillRect, corner, corner, fillPaint)

        if (ctx.preset.id == PresetId.CATALOGO_LIMPIO) {
            val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = ctx.preset.palette.frameColor.toInt()
                strokeWidth = w * 0.0025f
            }
            canvas.drawRoundRect(pillRect, corner, corner, border)
        }

        val textBaseline = pillRect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(badgeText, pillRect.centerX(), textBaseline, textPaint)
    }

    private fun drawFooter(canvas: Canvas, ctx: OverlayContext) {
        if (ctx.preset.id == PresetId.CATALOGO_LIMPIO) {
            drawCatalogFooterBar(canvas, ctx)
            return
        }
        drawPillFooter(canvas, ctx)
    }

    private fun drawCatalogFooterBar(canvas: Canvas, ctx: OverlayContext) {
        val w = canvas.width.toFloat()
        val frame = ctx.layout.frameRect
        val barTop = frame.bottom - w * 0.095f
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ctx.preset.palette.frameColor.toInt()
            strokeWidth = w * 0.0025f
        }
        canvas.drawLine(frame.left, barTop, frame.right, barTop, dividerPaint)

        val parts = listOf(
            ctx.metadata.productTitle.trim(),
            ctx.metadata.sizeRange.trim(),
            ctx.metadata.priceText.trim(),
        ).filter { it.isNotEmpty() }
        if (parts.isEmpty()) return

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ctx.preset.palette.textPrimary.toInt()
            textSize = w * 0.028f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val centerY = (barTop + frame.bottom) / 2f
        val baseline = centerY - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(parts.joinToString("   |   "), w * 0.5f, baseline, textPaint)
    }

    private fun drawPillFooter(canvas: Canvas, ctx: OverlayContext) {
        val sizeText = ctx.metadata.sizeRange.trim()
        val priceText = ctx.metadata.priceText.trim()
        if (sizeText.isEmpty() && priceText.isEmpty()) return

        val w = canvas.width.toFloat()
        val y = ctx.layout.frameRect.bottom - w * 0.032f
        val pillH = w * 0.072f

        if (ctx.preset.id == PresetId.LINO_MADERA) {
            val combined = listOf(sizeText, priceText).filter { it.isNotEmpty() }.joinToString(" • ")
            drawSinglePill(
                canvas,
                PillDrawSpec(
                    text = combined,
                    centerX = w * 0.5f,
                    centerY = y,
                    height = pillH,
                    bgColor = ctx.preset.palette.priceBackground.toInt(),
                    textColor = ctx.preset.palette.priceText.toInt(),
                    textSize = w * 0.030f,
                    cornerRadius = w * 0.012f,
                ),
            )
            return
        }

        if (sizeText.isNotEmpty() && priceText.isNotEmpty()) {
            drawSinglePill(
                canvas,
                PillDrawSpec(
                    text = sizeText,
                    centerX = w * 0.34f,
                    centerY = y,
                    height = pillH,
                    bgColor = 0xFFFFFFFF.toInt(),
                    textColor = ctx.preset.palette.textPrimary.toInt(),
                    textSize = w * 0.031f,
                    cornerRadius = pillH / 2f,
                ),
            )
            drawSinglePill(
                canvas,
                PillDrawSpec(
                    text = priceText,
                    centerX = w * 0.69f,
                    centerY = y,
                    height = pillH,
                    bgColor = ctx.preset.palette.priceBackground.toInt(),
                    textColor = ctx.preset.palette.priceText.toInt(),
                    textSize = w * 0.034f,
                    cornerRadius = pillH / 2f,
                ),
            )
            return
        }

        drawSinglePill(
            canvas,
            PillDrawSpec(
                text = priceText.ifEmpty { sizeText },
                centerX = w * 0.5f,
                centerY = y,
                height = pillH,
                bgColor = ctx.preset.palette.priceBackground.toInt(),
                textColor = ctx.preset.palette.priceText.toInt(),
                textSize = w * 0.034f,
                cornerRadius = pillH / 2f,
            ),
        )
    }

    private fun drawSinglePill(canvas: Canvas, spec: PillDrawSpec) {
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.textColor
            textSize = spec.textSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val padX = canvas.width * 0.038f
        val pillW = textPaint.measureText(spec.text) + padX * 2f
        val rect = RectF(
            spec.centerX - pillW / 2f,
            spec.centerY - spec.height / 2f,
            spec.centerX + pillW / 2f,
            spec.centerY + spec.height / 2f,
        )
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = spec.bgColor }
        canvas.drawRoundRect(rect, spec.cornerRadius, spec.cornerRadius, bgPaint)

        val baseline = rect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(spec.text, rect.centerX(), baseline, textPaint)
    }
}

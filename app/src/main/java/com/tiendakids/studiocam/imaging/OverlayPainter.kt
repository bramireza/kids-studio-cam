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
import com.tiendakids.studiocam.domain.model.PriceDisplayModel
import com.tiendakids.studiocam.domain.model.PriceFormatter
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

private data class OfferPillSpec(
    val strikethroughText: String,
    val offerText: String,
    val centerX: Float,
    val centerY: Float,
    val height: Float,
    val bgColor: Int,
    val textColor: Int,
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
        val isCentered = ctx.preset.centeredHeader
        val insetX = if (ctx.preset.id == PresetId.VICHY_PASTEL) w * 0.08f else w * 0.045f
        val insetTop = if (ctx.preset.id == PresetId.VICHY_PASTEL) w * 0.115f else w * 0.074f

        val logo = ctx.logoBitmap
        if (logo != null) {
            val targetH = w * 0.085f
            val targetW = targetH * (logo.width.toFloat() / logo.height.toFloat().coerceAtLeast(1f))
            val left = if (isCentered) (w - targetW) / 2f else frame.left + insetX
            val top = frame.top + w * 0.045f
            canvas.drawBitmap(logo, null, RectF(left, top, left + targetW, top + targetH), null)
            return
        }

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ctx.preset.palette.textPrimary.toInt()
            textSize = w * if (isCentered) 0.040f else 0.030f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = if (isCentered) Paint.Align.CENTER else Paint.Align.LEFT
        }
        val x = if (isCentered) w * 0.5f else frame.left + insetX
        val y = frame.top + insetTop
        val headerText = if (isCentered && ctx.config.storeSubtitle.isNotBlank()) {
            "${ctx.config.storeName} ${ctx.config.storeSubtitle}".uppercase()
        } else {
            ctx.config.storeName.uppercase()
        }
        canvas.drawText(headerText, x, y, namePaint)

        if (!isCentered && ctx.config.storeSubtitle.isNotBlank()) {
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ctx.preset.palette.textPrimary.toInt()
                textSize = w * 0.044f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText(ctx.config.storeSubtitle.uppercase(), x, y + w * 0.046f, subPaint)
        }
    }

    private fun drawBadge(canvas: Canvas, ctx: OverlayContext) {
        val badgeText = ctx.metadata.badgeText.trim()
        if (badgeText.isEmpty()) return

        val w = canvas.width.toFloat()
        val frame = ctx.layout.frameRect
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ctx.preset.palette.badgeText.toInt()
            textSize = w * 0.024f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val pillH = w * 0.054f
        val pillW = textPaint.measureText(badgeText) + w * 0.062f

        val rightMargin = if (ctx.preset.id == PresetId.VICHY_PASTEL) w * 0.08f else w * 0.04f
        val centerX = if (ctx.preset.centeredHeader) w * 0.5f else frame.right - pillW * 0.5f - rightMargin
        val topY = when {
            ctx.preset.centeredHeader -> frame.top + w * 0.098f
            ctx.preset.id == PresetId.VICHY_PASTEL -> frame.top + w * 0.085f
            else -> frame.top + w * 0.045f
        }
        val pillRect = RectF(centerX - pillW / 2f, topY, centerX + pillW / 2f, topY + pillH)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ctx.preset.palette.badgeBackground.toInt()
        }
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, fillPaint)

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = ctx.preset.palette.frameColor.toInt()
            strokeWidth = w * 0.0022f
        }
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, border)

        val textBaseline = pillRect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(badgeText, pillRect.centerX(), textBaseline, textPaint)
    }

    private fun drawFooter(canvas: Canvas, ctx: OverlayContext) {
        val priceModel = PriceFormatter.resolve(
            regularRaw = ctx.metadata.regularPrice,
            offerRaw = ctx.metadata.offerPrice,
        )
        if (ctx.preset.id == PresetId.ESTUDIO_CALIDO && priceModel.strikethroughPrice == null) {
            drawCatalogFooterBar(canvas, ctx, priceModel)
            return
        }
        drawPillFooter(canvas, ctx, priceModel)
    }

    private fun drawCatalogFooterBar(
        canvas: Canvas,
        ctx: OverlayContext,
        priceModel: PriceDisplayModel,
    ) {
        val w = canvas.width.toFloat()
        val frame = ctx.layout.frameRect
        val barTop = frame.bottom - w * 0.095f
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ctx.preset.palette.frameColor.toInt()
            strokeWidth = w * 0.0025f
        }
        canvas.drawLine(frame.left, barTop, frame.right, barTop, dividerPaint)

        val parts = listOfNotNull(
            ctx.metadata.productTitle.trim().takeIf { it.isNotEmpty() },
            ctx.metadata.sizeRange.trim().takeIf { it.isNotEmpty() },
            priceModel.mainPrice,
        )
        if (parts.isEmpty()) return

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ctx.preset.palette.textPrimary.toInt()
            textSize = w * 0.028f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val centerY = (barTop + frame.bottom) / 2f
        val baseline = centerY - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(parts.joinToString("   |   "), w * 0.5f, baseline, textPaint)
    }

    private fun drawPillFooter(
        canvas: Canvas,
        ctx: OverlayContext,
        priceModel: PriceDisplayModel,
    ) {
        val sizeText = ctx.metadata.sizeRange.trim()
        val mainPrice = priceModel.mainPrice
        if (sizeText.isEmpty() && mainPrice == null) return

        val w = canvas.width.toFloat()
        val bottomLift = if (ctx.preset.id == PresetId.VICHY_PASTEL) w * 0.088f else w * 0.036f
        val y = ctx.layout.frameRect.bottom - bottomLift
        val pillH = w * 0.072f
        val priceBg = if (priceModel.isOffer) {
            ctx.preset.palette.offerBackground.toInt()
        } else {
            ctx.preset.palette.priceBackground.toInt()
        }
        val priceFg = if (priceModel.isOffer) {
            ctx.preset.palette.offerText.toInt()
        } else {
            ctx.preset.palette.priceText.toInt()
        }

        // Case 1: Strikethrough original price + offer price
        if (priceModel.strikethroughPrice != null && mainPrice != null) {
            val sizeCenterX = if (sizeText.isNotEmpty()) w * 0.27f else w * 0.5f
            val priceCenterX = if (sizeText.isNotEmpty()) w * 0.67f else w * 0.5f
            if (sizeText.isNotEmpty()) {
                drawSinglePill(
                    canvas,
                    PillDrawSpec(
                        text = sizeText,
                        centerX = sizeCenterX,
                        centerY = y,
                        height = pillH,
                        bgColor = 0xFFFFFFFF.toInt(),
                        textColor = ctx.preset.palette.textPrimary.toInt(),
                        textSize = w * 0.028f,
                        cornerRadius = pillH / 2f,
                    ),
                )
            }
            drawOfferPricePill(
                canvas,
                OfferPillSpec(
                    strikethroughText = priceModel.strikethroughPrice,
                    offerText = mainPrice,
                    centerX = priceCenterX,
                    centerY = y,
                    height = pillH,
                    bgColor = priceBg,
                    textColor = priceFg,
                    cornerRadius = pillH / 2f,
                ),
            )
            return
        }

        // Case 2: Single price + sizes
        if (sizeText.isNotEmpty() && mainPrice != null) {
            if (ctx.preset.centeredHeader) {
                drawSinglePill(
                    canvas,
                    PillDrawSpec(
                        text = "$sizeText • $mainPrice",
                        centerX = w * 0.5f,
                        centerY = y,
                        height = pillH,
                        bgColor = priceBg,
                        textColor = priceFg,
                        textSize = w * 0.030f,
                        cornerRadius = w * 0.016f,
                    ),
                )
                return
            }
            drawSinglePill(
                canvas,
                PillDrawSpec(
                    text = sizeText,
                    centerX = w * 0.34f,
                    centerY = y,
                    height = pillH,
                    bgColor = 0xFFFFFFFF.toInt(),
                    textColor = ctx.preset.palette.textPrimary.toInt(),
                    textSize = w * 0.030f,
                    cornerRadius = pillH / 2f,
                ),
            )
            drawSinglePill(
                canvas,
                PillDrawSpec(
                    text = mainPrice,
                    centerX = w * 0.69f,
                    centerY = y,
                    height = pillH,
                    bgColor = priceBg,
                    textColor = priceFg,
                    textSize = w * 0.034f,
                    cornerRadius = pillH / 2f,
                ),
            )
            return
        }

        // Case 3: Only size OR only price
        drawSinglePill(
            canvas,
            PillDrawSpec(
                text = mainPrice ?: sizeText,
                centerX = w * 0.5f,
                centerY = y,
                height = pillH,
                bgColor = if (mainPrice != null) priceBg else 0xFFFFFFFF.toInt(),
                textColor = if (mainPrice != null) priceFg else ctx.preset.palette.textPrimary.toInt(),
                textSize = w * 0.033f,
                cornerRadius = pillH / 2f,
            ),
        )
    }

    private fun drawOfferPricePill(canvas: Canvas, spec: OfferPillSpec) {
        val w = canvas.width.toFloat()
        val oldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.textColor
            alpha = 205
            textSize = w * 0.024f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            isStrikeThruText = true
            textAlign = Paint.Align.LEFT
        }
        val newPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.textColor
            textSize = w * 0.033f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }

        val oldW = oldPaint.measureText(spec.strikethroughText)
        val newW = newPaint.measureText(spec.offerText)
        val gap = w * 0.016f
        val padX = w * 0.032f
        val pillW = oldW + gap + newW + padX * 2f

        val rect = RectF(
            spec.centerX - pillW / 2f,
            spec.centerY - spec.height / 2f,
            spec.centerX + pillW / 2f,
            spec.centerY + spec.height / 2f,
        )
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = spec.bgColor }
        canvas.drawRoundRect(rect, spec.cornerRadius, spec.cornerRadius, bgPaint)

        val startX = rect.left + padX
        val oldBaseline = rect.centerY() - (oldPaint.descent() + oldPaint.ascent()) / 2f
        val newBaseline = rect.centerY() - (newPaint.descent() + newPaint.ascent()) / 2f
        canvas.drawText(spec.strikethroughText, startX, oldBaseline, oldPaint)
        canvas.drawText(spec.offerText, startX + oldW + gap, newBaseline, newPaint)
    }

    private fun drawSinglePill(canvas: Canvas, spec: PillDrawSpec) {
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.textColor
            textSize = spec.textSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val padX = canvas.width * 0.036f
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

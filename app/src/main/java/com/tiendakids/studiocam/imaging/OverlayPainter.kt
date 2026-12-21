package com.tiendakids.studiocam.imaging

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.tiendakids.studiocam.domain.layout.CompositionLayout
import com.tiendakids.studiocam.domain.model.PhotoMetadata
import com.tiendakids.studiocam.domain.model.PresetDefinition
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
        val insetX = if (ctx.preset.hasEmbeddedCardFrame) w * 0.085f else w * 0.048f
        val insetTop = if (ctx.preset.hasEmbeddedCardFrame) w * 0.115f else w * 0.076f

        val logo = ctx.logoBitmap
        if (logo != null) {
            val targetH = w * 0.085f
            val targetW = targetH * (logo.width.toFloat() / logo.height.toFloat().coerceAtLeast(1f))
            val left = if (isCentered) (w - targetW) / 2f else frame.left + insetX
            val top = frame.top + if (ctx.preset.hasEmbeddedCardFrame) w * 0.068f else w * 0.042f
            canvas.drawBitmap(logo, null, RectF(left, top, left + targetW, top + targetH), null)
            return
        }

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ctx.preset.palette.textPrimary.toInt()
            textSize = w * if (isCentered) 0.036f else 0.029f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = if (isCentered) Paint.Align.CENTER else Paint.Align.LEFT
        }
        val headerText = if (isCentered && ctx.config.storeSubtitle.isNotBlank()) {
            "${ctx.config.storeName} ${ctx.config.storeSubtitle}".uppercase()
        } else {
            ctx.config.storeName.uppercase()
        }
        val maxTextW = (frame.right - frame.left) * if (isCentered) 0.80f else 0.56f
        val measured = namePaint.measureText(headerText)
        if (measured > maxTextW && measured > 1f) {
            namePaint.textSize = namePaint.textSize * (maxTextW / measured)
        }

        val x = if (isCentered) w * 0.5f else frame.left + insetX
        val y = frame.top + insetTop

        // Soft frosted pill behind store title so pine branches, confetti, or dark props NEVER obscure it
        val textW = namePaint.measureText(headerText)
        val padX = w * 0.030f
        val padY = w * 0.014f
        val fm = namePaint.fontMetrics
        val pillLeft = if (isCentered) x - textW / 2f - padX else x - padX
        val pillRight = if (isCentered) x + textW / 2f + padX else x + textW + padX
        val pillTop = y + fm.ascent - padY
        val pillBottom = y + fm.descent + padY
        val pillRect = RectF(pillLeft, pillTop, pillRight, pillBottom)
        val pillRadius = pillRect.height() / 2f
        val isLightText = isBrightColor(ctx.preset.palette.textPrimary.toInt())
        val backdropPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isLightText) 0xCC161822.toInt() else 0xE6FFFFFF.toInt()
        }
        canvas.drawRoundRect(pillRect, pillRadius, pillRadius, backdropPaint)
        canvas.drawText(headerText, x, y, namePaint)

        if (!isCentered && ctx.config.storeSubtitle.isNotBlank()) {
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ctx.preset.palette.textPrimary.toInt()
                textSize = w * 0.038f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val subText = ctx.config.storeSubtitle.uppercase()
            val subY = pillBottom + w * 0.040f
            val subW = subPaint.measureText(subText)
            val subFm = subPaint.fontMetrics
            val subRect = RectF(x - padX * 0.7f, subY + subFm.ascent - padY * 0.6f, x + subW + padX * 0.7f, subY + subFm.descent + padY * 0.6f)
            canvas.drawRoundRect(subRect, subRect.height() / 2f, subRect.height() / 2f, backdropPaint)
            canvas.drawText(subText, x, subY, subPaint)
        }
    }

    private fun isBrightColor(argb: Int): Boolean {
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        return (r * 299 + g * 587 + b * 114) / 1000 > 155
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

        val rightMargin = if (ctx.preset.hasEmbeddedCardFrame) w * 0.085f else w * 0.042f
        val centerX = if (ctx.preset.centeredHeader) w * 0.5f else frame.right - pillW * 0.5f - rightMargin
        val topY = when {
            ctx.preset.centeredHeader -> frame.top + w * 0.110f
            ctx.preset.hasEmbeddedCardFrame -> frame.top + w * 0.085f
            else -> frame.top + w * 0.045f
        }
        val pillRect = RectF(centerX - pillW / 2f, topY, centerX + pillW / 2f, topY + pillH)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ctx.preset.palette.badgeBackground.toInt()
        }
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, fillPaint)

        val textBaseline = pillRect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(badgeText, pillRect.centerX(), textBaseline, textPaint)
    }

    private fun drawFooter(canvas: Canvas, ctx: OverlayContext) {
        val priceModel = PriceFormatter.resolve(
            regularRaw = ctx.metadata.regularPrice,
            offerRaw = ctx.metadata.offerPrice,
        )
        drawPillFooter(canvas, ctx, priceModel)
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
        val bottomLift = if (ctx.preset.hasEmbeddedCardFrame) w * 0.090f else w * 0.040f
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

        if (priceModel.strikethroughPrice != null && mainPrice != null) {
            val sizeCenterX = if (sizeText.isNotEmpty()) w * 0.28f else w * 0.5f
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
                        cornerRadius = pillH / 2f,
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
                    bgColor = 0xF5F4F5F8.toInt(),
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

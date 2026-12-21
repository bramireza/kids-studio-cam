package com.tiendakids.studiocam.imaging

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.tiendakids.studiocam.domain.layout.CompositionLayoutCalculator
import com.tiendakids.studiocam.domain.layout.LayoutRequest
import com.tiendakids.studiocam.domain.layout.RectFModel
import com.tiendakids.studiocam.domain.model.PhotoMetadata
import com.tiendakids.studiocam.domain.model.PresetCatalog
import com.tiendakids.studiocam.domain.model.StoreConfig

data class RenderCompositionRequest(
    val cutoutBitmap: Bitmap,
    val config: StoreConfig,
    val metadata: PhotoMetadata,
    val logoBitmap: Bitmap? = null,
    val previewScaleDown: Float = 1.0f,
    val aiRetouchedStage: Bitmap? = null,
)

private data class BitmapPlacement(
    val bitmap: Bitmap,
    val targetRect: RectF,
)

class TemplateCanvasRenderer(private val context: Context) {
    fun render(request: RenderCompositionRequest): Bitmap {
        val preset = PresetCatalog.byId(request.metadata.preset)
        val scale = request.previewScaleDown.coerceIn(0.25f, 1.0f)
        val canvasWidth = (request.metadata.format.widthPx * scale).toInt()
        val canvasHeight = (request.metadata.format.heightPx * scale).toInt()

        val output = Bitmap.createBitmap(canvasWidth, canvasHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        val layout = CompositionLayoutCalculator.calculate(
            LayoutRequest(
                canvasWidth = canvasWidth,
                canvasHeight = canvasHeight,
                subjectWidth = request.cutoutBitmap.width,
                subjectHeight = request.cutoutBitmap.height,
                scale = request.metadata.productScale,
                offsetXRatio = request.metadata.offsetXRatio,
                offsetYRatio = request.metadata.offsetYRatio,
            ),
        )

        val aiStage = request.aiRetouchedStage
        if (aiStage != null) {
            val stagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(aiStage, null, RectF(0f, 0f, canvasWidth.toFloat(), canvasHeight.toFloat()), stagePaint)
        } else {
            BackgroundPainter.drawBackground(canvas, context, preset)
            drawSoftStudioShadow(canvas, BitmapPlacement(request.cutoutBitmap, layout.subjectRect.toAndroidRectF()))
            drawSubject(canvas, BitmapPlacement(request.cutoutBitmap, layout.subjectRect.toAndroidRectF()))
        }

        BackgroundPainter.drawFrame(canvas, FrameDrawRequest(preset, layout.frameRect))
        OverlayPainter.drawOverlays(
            canvas = canvas,
            ctx = OverlayContext(
                preset = preset,
                config = request.config,
                metadata = request.metadata,
                layout = layout,
                logoBitmap = request.logoBitmap,
            ),
        )
        return output
    }

    /**
     * Renders ONLY the preset backdrop + softly shadowed garment (without frame, store title,
     * badge, or price pill) so AI retouching irons wrinkles and creates a natural contact shadow
     * while keeping all catalog typography vector-sharp when overlaid afterwards.
     */
    fun renderStageWithoutOverlays(
        request: RenderCompositionRequest,
        maxSidePx: Int = 768,
    ): Bitmap {
        val preset = PresetCatalog.byId(request.metadata.preset)
        val rawW = request.metadata.format.widthPx
        val rawH = request.metadata.format.heightPx
        val factor = maxSidePx.toFloat() / maxOf(rawW, rawH).coerceAtLeast(1)
        val canvasWidth = ((rawW * factor).toInt() / 16).coerceAtLeast(32) * 16
        val canvasHeight = ((rawH * factor).toInt() / 16).coerceAtLeast(32) * 16

        val output = Bitmap.createBitmap(canvasWidth, canvasHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val layout = CompositionLayoutCalculator.calculate(
            LayoutRequest(
                canvasWidth = canvasWidth,
                canvasHeight = canvasHeight,
                subjectWidth = request.cutoutBitmap.width,
                subjectHeight = request.cutoutBitmap.height,
                scale = request.metadata.productScale,
                offsetXRatio = request.metadata.offsetXRatio,
                offsetYRatio = request.metadata.offsetYRatio,
            ),
        )

        BackgroundPainter.drawBackground(canvas, context, preset)
        drawSoftStudioShadow(canvas, BitmapPlacement(request.cutoutBitmap, layout.subjectRect.toAndroidRectF()))
        drawSubject(canvas, BitmapPlacement(request.cutoutBitmap, layout.subjectRect.toAndroidRectF()))
        return output
    }

    private fun drawSoftStudioShadow(canvas: Canvas, placement: BitmapPlacement) {
        val targetW = placement.targetRect.width().toInt().coerceAtLeast(1)
        val targetH = placement.targetRect.height().toInt().coerceAtLeast(1)
        val scaledSubject = Bitmap.createScaledBitmap(placement.bitmap, targetW, targetH, true)
        val w = canvas.width.toFloat()

        // Use extractAlpha(blurPaint, offset) so Android bakes real Gaussian blur into a padded alpha mask
        drawBlurredShadowLayer(
            canvas = canvas,
            scaledSubject = scaledSubject,
            baseRect = placement.targetRect,
            blurRadius = (w * 0.026f).coerceAtLeast(8f),
            dx = w * 0.004f,
            dy = w * 0.015f,
            color = 0x24201812,
        )
        drawBlurredShadowLayer(
            canvas = canvas,
            scaledSubject = scaledSubject,
            baseRect = placement.targetRect,
            blurRadius = (w * 0.009f).coerceAtLeast(3f),
            dx = w * 0.001f,
            dy = w * 0.004f,
            color = 0x331B140E,
        )

        if (scaledSubject !== placement.bitmap) {
            scaledSubject.recycle()
        }
    }

    private fun drawBlurredShadowLayer(
        canvas: Canvas,
        scaledSubject: Bitmap,
        baseRect: RectF,
        blurRadius: Float,
        dx: Float,
        dy: Float,
        color: Int,
    ) {
        val blurPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            maskFilter = BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL)
        }
        val offset = IntArray(2)
        val blurredMask = scaledSubject.extractAlpha(blurPaint, offset)
        val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
        }
        canvas.drawBitmap(
            blurredMask,
            baseRect.left + offset[0] + dx,
            baseRect.top + offset[1] + dy,
            tintPaint,
        )
        blurredMask.recycle()
    }

    private fun drawSubject(canvas: Canvas, placement: BitmapPlacement) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(placement.bitmap, null, placement.targetRect, paint)
    }

    private fun RectFModel.toAndroidRectF(): RectF = RectF(left, top, right, bottom)
}

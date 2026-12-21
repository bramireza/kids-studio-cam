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

        BackgroundPainter.drawBackground(canvas, context, preset)
        BackgroundPainter.drawFrame(canvas, FrameDrawRequest(preset, layout.frameRect))
        drawGroundedDualShadow(canvas, BitmapPlacement(request.cutoutBitmap, layout.subjectRect.toAndroidRectF()))
        drawSubject(canvas, BitmapPlacement(request.cutoutBitmap, layout.subjectRect.toAndroidRectF()))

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

    private fun drawGroundedDualShadow(canvas: Canvas, placement: BitmapPlacement) {
        val alphaMask = placement.bitmap.extractAlpha()
        val w = canvas.width.toFloat()

        // 1. Wide ambient drop shadow for realistic studio depth
        val ambientRect = RectF(
            placement.targetRect.left + w * 0.006f,
            placement.targetRect.top + w * 0.016f,
            placement.targetRect.right + w * 0.006f,
            placement.targetRect.bottom + w * 0.016f,
        )
        val ambientPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x26221B14
            maskFilter = BlurMaskFilter((w * 0.022f).coerceAtLeast(5f), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawBitmap(alphaMask, null, ambientRect, ambientPaint)

        // 2. Tight contact shadow right under the garment edge so it looks physically resting on the cloth
        val contactRect = RectF(
            placement.targetRect.left + w * 0.002f,
            placement.targetRect.top + w * 0.005f,
            placement.targetRect.right + w * 0.002f,
            placement.targetRect.bottom + w * 0.005f,
        )
        val contactPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x421E1812
            maskFilter = BlurMaskFilter((w * 0.007f).coerceAtLeast(2f), BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawBitmap(alphaMask, null, contactRect, contactPaint)

        alphaMask.recycle()
    }

    private fun drawSubject(canvas: Canvas, placement: BitmapPlacement) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(placement.bitmap, null, placement.targetRect, paint)
    }

    private fun RectFModel.toAndroidRectF(): RectF = RectF(left, top, right, bottom)
}

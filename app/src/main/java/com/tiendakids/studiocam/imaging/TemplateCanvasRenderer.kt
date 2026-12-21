package com.tiendakids.studiocam.imaging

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

class TemplateCanvasRenderer {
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

        BackgroundPainter.drawBackground(canvas, preset)
        BackgroundPainter.drawFrame(canvas, FrameDrawRequest(preset, layout.frameRect))
        drawSoftDropShadow(canvas, BitmapPlacement(request.cutoutBitmap, layout.shadowRect.toAndroidRectF()))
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

    private fun drawSoftDropShadow(canvas: Canvas, placement: BitmapPlacement) {
        val alphaMask = placement.bitmap.extractAlpha()
        val blurRadius = (canvas.width * 0.018f).coerceAtLeast(4f)
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x38201B16
            maskFilter = BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawBitmap(alphaMask, null, placement.targetRect, shadowPaint)
        alphaMask.recycle()
    }

    private fun drawSubject(canvas: Canvas, placement: BitmapPlacement) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(placement.bitmap, null, placement.targetRect, paint)
    }

    private fun RectFModel.toAndroidRectF(): RectF = RectF(left, top, right, bottom)
}

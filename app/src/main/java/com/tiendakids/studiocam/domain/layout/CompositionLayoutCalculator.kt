package com.tiendakids.studiocam.domain.layout

import kotlin.math.min

data class RectFModel(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
}

data class LayoutRequest(
    val canvasWidth: Int,
    val canvasHeight: Int,
    val subjectWidth: Int,
    val subjectHeight: Int,
    val scale: Float = 1.0f,
    val offsetXRatio: Float = 0.0f,
    val offsetYRatio: Float = 0.0f,
)

data class CompositionLayout(
    val frameRect: RectFModel,
    val subjectRect: RectFModel,
    val shadowRect: RectFModel,
    val headerCenterY: Float,
    val footerCenterY: Float,
)

object CompositionLayoutCalculator {
    private const val FRAME_MARGIN_RATIO = 0.045f
    private const val HEADER_BAND_RATIO = 0.14f
    private const val FOOTER_BAND_RATIO = 0.13f
    private const val SUBJECT_SAFE_FILL = 0.84f
    private const val MIN_SCALE = 0.5f
    private const val MAX_SCALE = 1.8f
    private const val MAX_PAN_RATIO = 0.35f
    private const val SHADOW_OFFSET_Y_RATIO = 0.018f
    private const val SHADOW_OFFSET_X_RATIO = 0.008f

    fun calculate(request: LayoutRequest): CompositionLayout {
        require(request.canvasWidth > 0 && request.canvasHeight > 0) {
            "Canvas dimensions must be positive"
        }
        require(request.subjectWidth > 0 && request.subjectHeight > 0) {
            "Subject dimensions must be positive"
        }

        val width = request.canvasWidth.toFloat()
        val height = request.canvasHeight.toFloat()
        val margin = min(width, height) * FRAME_MARGIN_RATIO
        val frameRect = RectFModel(
            left = margin,
            top = margin,
            right = width - margin,
            bottom = height - margin,
        )

        val safeTop = frameRect.top + frameRect.height * HEADER_BAND_RATIO
        val safeBottom = frameRect.bottom - frameRect.height * FOOTER_BAND_RATIO
        val safeWidth = frameRect.width * SUBJECT_SAFE_FILL
        val safeHeight = (safeBottom - safeTop) * SUBJECT_SAFE_FILL

        val clampedScale = request.scale.coerceIn(MIN_SCALE, MAX_SCALE)
        val fitScale = min(safeWidth / request.subjectWidth, safeHeight / request.subjectHeight)
        val targetWidth = request.subjectWidth * fitScale * clampedScale
        val targetHeight = request.subjectHeight * fitScale * clampedScale

        val panX = request.offsetXRatio.coerceIn(-MAX_PAN_RATIO, MAX_PAN_RATIO) * frameRect.width
        val panY = request.offsetYRatio.coerceIn(-MAX_PAN_RATIO, MAX_PAN_RATIO) * frameRect.height

        val centerX = frameRect.centerX + panX
        val centerY = (safeTop + safeBottom) / 2f + panY

        val subjectRect = RectFModel(
            left = centerX - targetWidth / 2f,
            top = centerY - targetHeight / 2f,
            right = centerX + targetWidth / 2f,
            bottom = centerY + targetHeight / 2f,
        )

        val shadowShiftX = width * SHADOW_OFFSET_X_RATIO
        val shadowShiftY = height * SHADOW_OFFSET_Y_RATIO
        val shadowRect = RectFModel(
            left = subjectRect.left + shadowShiftX,
            top = subjectRect.top + shadowShiftY,
            right = subjectRect.right + shadowShiftX,
            bottom = subjectRect.bottom + shadowShiftY,
        )

        return CompositionLayout(
            frameRect = frameRect,
            subjectRect = subjectRect,
            shadowRect = shadowRect,
            headerCenterY = frameRect.top + frameRect.height * (HEADER_BAND_RATIO * 0.55f),
            footerCenterY = frameRect.bottom - frameRect.height * (FOOTER_BAND_RATIO * 0.45f),
        )
    }
}

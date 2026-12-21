package com.tiendakids.studiocam.domain.layout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CompositionLayoutCalculatorTest {
    @Test
    fun `centers subject proportionally inside square canvas`() {
        val layout = CompositionLayoutCalculator.calculate(
            LayoutRequest(
                canvasWidth = 1000,
                canvasHeight = 1000,
                subjectWidth = 800,
                subjectHeight = 400,
            ),
        )

        assertEquals(500f, layout.subjectRect.centerX, 0.5f)
        assertEquals(2.0f, layout.subjectRect.width / layout.subjectRect.height, 0.01f)
        assertTrue(layout.shadowRect.top > layout.subjectRect.top)
        assertTrue(layout.headerCenterY < layout.subjectRect.top)
        assertTrue(layout.footerCenterY > layout.subjectRect.bottom)
    }

    @Test
    fun `clamps extreme scale and pan ratios safely`() {
        val extreme = CompositionLayoutCalculator.calculate(
            LayoutRequest(
                canvasWidth = 1000,
                canvasHeight = 1000,
                subjectWidth = 500,
                subjectHeight = 500,
                scale = 9.0f,
                offsetXRatio = 5.0f,
                offsetYRatio = -5.0f,
            ),
        )
        val maxed = CompositionLayoutCalculator.calculate(
            LayoutRequest(
                canvasWidth = 1000,
                canvasHeight = 1000,
                subjectWidth = 500,
                subjectHeight = 500,
                scale = 1.8f,
                offsetXRatio = 0.35f,
                offsetYRatio = -0.35f,
            ),
        )

        assertEquals(maxed.subjectRect, extreme.subjectRect)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects non-positive canvas width`() {
        CompositionLayoutCalculator.calculate(
            LayoutRequest(canvasWidth = 0, canvasHeight = 1000, subjectWidth = 500, subjectHeight = 500),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects non-positive subject height`() {
        CompositionLayoutCalculator.calculate(
            LayoutRequest(canvasWidth = 1000, canvasHeight = 1000, subjectWidth = 500, subjectHeight = 0),
        )
    }
}

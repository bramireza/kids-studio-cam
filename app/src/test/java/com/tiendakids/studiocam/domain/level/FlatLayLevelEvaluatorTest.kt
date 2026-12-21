package com.tiendakids.studiocam.domain.level

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlatLayLevelEvaluatorTest {
    @Test
    fun `locks level when phone is flat facing down`() {
        val state = FlatLayLevelEvaluator.evaluate(AccelerometerSample(x = 0.2f, y = -0.1f, z = 9.8f))
        assertTrue(state.isLevel)
        assertEquals(LevelHint.LEVEL_LOCKED, state.hint)
    }

    @Test
    fun `detects horizontal tilt directions`() {
        val left = FlatLayLevelEvaluator.evaluate(AccelerometerSample(x = 2.0f, y = 0.0f, z = 9.6f))
        val right = FlatLayLevelEvaluator.evaluate(AccelerometerSample(x = -2.0f, y = 0.0f, z = 9.6f))
        assertFalse(left.isLevel)
        assertEquals(LevelHint.TILT_LEFT, left.hint)
        assertEquals(LevelHint.TILT_RIGHT, right.hint)
    }

    @Test
    fun `detects phone held upright instead of flat-lay`() {
        val upright = FlatLayLevelEvaluator.evaluate(AccelerometerSample(x = 0.1f, y = 9.7f, z = 0.4f))
        assertFalse(upright.isLevel)
        assertEquals(LevelHint.NOT_POINTING_DOWN, upright.hint)
    }
}

package com.tiendakids.studiocam.domain.level

import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoQualityCoachTest {
    private val levelOk = FlatLayLevelState(0.5f, -0.4f, isLevel = true, hint = LevelHint.LEVEL_LOCKED)
    private val tilted = FlatLayLevelState(8.0f, 0.0f, isLevel = false, hint = LevelHint.TILT_LEFT)
    private val upright = FlatLayLevelState(90f, 90f, isLevel = false, hint = LevelHint.NOT_POINTING_DOWN)

    @Test
    fun `returns READY when lighting and level are both clean`() {
        val status = PhotoQualityCoach.evaluate(PhotoCoachInput(levelOk, averageLuma = 145f))
        assertEquals(PhotoCoachStatus.READY, status)
    }

    @Test
    fun `prioritizes LOW_LIGHT warning before leveling`() {
        val status = PhotoQualityCoach.evaluate(PhotoCoachInput(tilted, averageLuma = 45f))
        assertEquals(PhotoCoachStatus.LOW_LIGHT, status)
    }

    @Test
    fun `flags OVEREXPOSED glare`() {
        val status = PhotoQualityCoach.evaluate(PhotoCoachInput(levelOk, averageLuma = 245f))
        assertEquals(PhotoCoachStatus.OVEREXPOSED, status)
    }

    @Test
    fun `prompts to point down when phone is upright`() {
        val status = PhotoQualityCoach.evaluate(PhotoCoachInput(upright, averageLuma = 130f))
        assertEquals(PhotoCoachStatus.POINT_DOWN, status)
    }

    @Test
    fun `prompts leveling when phone is tilted`() {
        val status = PhotoQualityCoach.evaluate(PhotoCoachInput(tilted, averageLuma = 130f))
        assertEquals(PhotoCoachStatus.NEEDS_LEVELING, status)
    }
}

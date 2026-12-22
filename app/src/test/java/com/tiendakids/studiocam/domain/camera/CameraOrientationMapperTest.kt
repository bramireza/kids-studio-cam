package com.tiendakids.studiocam.domain.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraOrientationMapperTest {
    @Test
    fun `maps cardinal sensor angles to CameraX surface rotations`() {
        assertEquals(
            CameraCaptureOrientation.PORTRAIT,
            CameraOrientationMapper.resolveFromSensor(0, CameraCaptureOrientation.LANDSCAPE_LEFT),
        )
        assertEquals(
            CameraCaptureOrientation.LANDSCAPE_RIGHT,
            CameraOrientationMapper.resolveFromSensor(90, CameraCaptureOrientation.PORTRAIT),
        )
        assertEquals(
            CameraCaptureOrientation.PORTRAIT_UPSIDE_DOWN,
            CameraOrientationMapper.resolveFromSensor(180, CameraCaptureOrientation.PORTRAIT),
        )
        assertEquals(
            CameraCaptureOrientation.LANDSCAPE_LEFT,
            CameraOrientationMapper.resolveFromSensor(270, CameraCaptureOrientation.PORTRAIT),
        )
        assertEquals(1, CameraCaptureOrientation.LANDSCAPE_LEFT.surfaceRotation)
        assertEquals(3, CameraCaptureOrientation.LANDSCAPE_RIGHT.surfaceRotation)
        assertTrue(CameraCaptureOrientation.LANDSCAPE_LEFT.isLandscape)
        assertFalse(CameraCaptureOrientation.PORTRAIT.isLandscape)
    }

    @Test
    fun `keeps last orientation when sensor reports unknown flat-lay position`() {
        val kept = CameraOrientationMapper.resolveFromSensor(-1, CameraCaptureOrientation.LANDSCAPE_LEFT)
        assertEquals(CameraCaptureOrientation.LANDSCAPE_LEFT, kept)
    }

    @Test
    fun `applies hysteresis near 45 degree boundary to avoid jitter`() {
        val stillPortrait = CameraOrientationMapper.resolveFromSensor(52, CameraCaptureOrientation.PORTRAIT)
        assertEquals(CameraCaptureOrientation.PORTRAIT, stillPortrait)

        val switchedLandscape = CameraOrientationMapper.resolveFromSensor(65, CameraCaptureOrientation.PORTRAIT)
        assertEquals(CameraCaptureOrientation.LANDSCAPE_RIGHT, switchedLandscape)
    }

    @Test
    fun `manual landscape lock forces horizontal capture even when flat on table`() {
        assertEquals(
            CameraCaptureOrientation.LANDSCAPE_LEFT,
            CameraOrientationMapper.effectiveOrientation(
                CameraCaptureOrientation.PORTRAIT,
                OrientationLockMode.LANDSCAPE,
            ),
        )
        assertEquals(
            CameraCaptureOrientation.LANDSCAPE_RIGHT,
            CameraOrientationMapper.effectiveOrientation(
                CameraCaptureOrientation.LANDSCAPE_RIGHT,
                OrientationLockMode.LANDSCAPE,
            ),
        )
        assertEquals(
            CameraCaptureOrientation.PORTRAIT,
            CameraOrientationMapper.effectiveOrientation(
                CameraCaptureOrientation.LANDSCAPE_LEFT,
                OrientationLockMode.PORTRAIT,
            ),
        )
    }
}

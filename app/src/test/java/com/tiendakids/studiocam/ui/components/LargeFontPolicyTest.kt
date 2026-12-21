package com.tiendakids.studiocam.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LargeFontPolicyTest {

    @Test
    fun `keeps icons on compact buttons at normal font scales`() {
        assertTrue(LargeFontPolicy.shouldShowCompactButtonIcon(1.0f))
        assertTrue(LargeFontPolicy.shouldShowCompactButtonIcon(1.2f))
    }

    @Test
    fun `hides decorative icons on compact buttons at large system font scales to prevent clipping`() {
        assertFalse(LargeFontPolicy.shouldShowCompactButtonIcon(1.35f))
        assertFalse(LargeFontPolicy.shouldShowCompactButtonIcon(1.6f))
        assertFalse(LargeFontPolicy.shouldShowCompactButtonIcon(2.0f))
    }
}

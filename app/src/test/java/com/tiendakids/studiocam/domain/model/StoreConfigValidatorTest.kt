package com.tiendakids.studiocam.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StoreConfigValidatorTest {
    @Test
    fun `default config is valid`() {
        val result = StoreConfigValidator.validate(StoreConfig())
        assertEquals(ValidationResult.Valid, result)
    }

    @Test
    fun `rejects blank store name`() {
        val result = StoreConfigValidator.validate(StoreConfig(storeName = "   "))
        assertTrue(result is ValidationResult.Invalid)
        val errors = (result as ValidationResult.Invalid).errors
        assertTrue(errors.contains(StoreConfigError.BLANK_STORE_NAME))
    }

    @Test
    fun `rejects store name, subtitle and badge exceeding limits`() {
        val result = StoreConfigValidator.validate(
            StoreConfig(
                storeName = "A".repeat(StoreConfigValidator.MAX_NAME_LENGTH + 1),
                storeSubtitle = "B".repeat(StoreConfigValidator.MAX_SUBTITLE_LENGTH + 1),
                defaultBadge = "C".repeat(StoreConfigValidator.MAX_BADGE_LENGTH + 1),
            ),
        )
        assertTrue(result is ValidationResult.Invalid)
        val errors = (result as ValidationResult.Invalid).errors
        assertEquals(
            setOf(
                StoreConfigError.STORE_NAME_TOO_LONG,
                StoreConfigError.SUBTITLE_TOO_LONG,
                StoreConfigError.BADGE_TOO_LONG,
            ),
            errors.toSet(),
        )
    }
}

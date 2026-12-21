package com.tiendakids.studiocam.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PriceFormatterTest {
    @Test
    fun `formats plain numbers with Soles prefix`() {
        assertEquals("S/ 49.90", PriceFormatter.formatSoles("49.90"))
        assertEquals("S/ 35", PriceFormatter.formatSoles("  35  "))
        assertEquals("", PriceFormatter.formatSoles("   "))
    }

    @Test
    fun `avoids duplicating existing currency prefixes`() {
        assertEquals("S/ 45.00", PriceFormatter.formatSoles("S/ 45.00"))
        assertEquals("S/ 45.00", PriceFormatter.formatSoles("s/45.00"))
        assertEquals("S/ 45.00", PriceFormatter.formatSoles("$ 45.00"))
    }

    @Test
    fun `resolves regular plus offer with strikethrough`() {
        val model = PriceFormatter.resolve(regularRaw = "59.90", offerRaw = "45.00")
        assertEquals("S/ 59.90", model.strikethroughPrice)
        assertEquals("S/ 45.00", model.mainPrice)
        assertTrue(model.isOffer)
    }

    @Test
    fun `resolves single regular price without strikethrough`() {
        val model = PriceFormatter.resolve(regularRaw = "59.90", offerRaw = "")
        assertNull(model.strikethroughPrice)
        assertEquals("S/ 59.90", model.mainPrice)
        assertFalse(model.isOffer)
    }

    @Test
    fun `resolves empty prices cleanly`() {
        val model = PriceFormatter.resolve(regularRaw = "", offerRaw = " ")
        assertNull(model.strikethroughPrice)
        assertNull(model.mainPrice)
        assertFalse(model.isOffer)
    }
}

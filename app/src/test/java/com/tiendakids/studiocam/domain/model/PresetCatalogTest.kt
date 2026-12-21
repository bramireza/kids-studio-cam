package com.tiendakids.studiocam.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetCatalogTest {
    @Test
    fun `catalog exposes all twenty-eight photographic presets`() {
        val all = PresetCatalog.all()
        assertEquals(28, all.size)
        assertEquals(PresetId.entries.toSet(), all.map { it.id }.toSet())
    }

    @Test
    fun `category filters split colorful, boutique, christmas, and new year cleanly`() {
        assertEquals(12, PresetCatalog.byCategory(PresetCategory.COLORFUL).size)
        assertEquals(4, PresetCatalog.byCategory(PresetCategory.BOUTIQUE).size)
        assertEquals(6, PresetCatalog.byCategory(PresetCategory.CHRISTMAS).size)
        assertEquals(6, PresetCatalog.byCategory(PresetCategory.NEW_YEAR).size)
        assertEquals(28, PresetCatalog.byCategory(null).size)
    }

    @Test
    fun `each preset resolves cleanly by id`() {
        PresetId.entries.forEach { id ->
            val preset = PresetCatalog.byId(id)
            assertEquals(id, preset.id)
            assertTrue(preset.displayName.isNotBlank())
        }
    }
}

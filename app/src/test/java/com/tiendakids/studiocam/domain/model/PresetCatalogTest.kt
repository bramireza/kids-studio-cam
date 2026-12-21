package com.tiendakids.studiocam.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetCatalogTest {
    @Test
    fun `catalog exposes all twelve presets`() {
        val all = PresetCatalog.all()
        assertEquals(12, all.size)
        assertEquals(PresetId.entries.toSet(), all.map { it.id }.toSet())
    }

    @Test
    fun `category filters split colorful and boutique presets cleanly`() {
        assertEquals(8, PresetCatalog.byCategory(PresetCategory.COLORFUL).size)
        assertEquals(4, PresetCatalog.byCategory(PresetCategory.BOUTIQUE).size)
        assertEquals(12, PresetCatalog.byCategory(null).size)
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

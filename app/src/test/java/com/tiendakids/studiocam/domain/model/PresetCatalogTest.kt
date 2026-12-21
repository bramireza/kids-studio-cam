package com.tiendakids.studiocam.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetCatalogTest {
    @Test
    fun `catalog exposes all four commercial presets`() {
        val all = PresetCatalog.all()
        assertEquals(4, all.size)
        assertEquals(PresetId.entries.toSet(), all.map { it.id }.toSet())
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

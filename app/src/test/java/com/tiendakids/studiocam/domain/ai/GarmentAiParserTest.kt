package com.tiendakids.studiocam.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GarmentAiParserTest {

    @Test
    fun `parses valid title and description from worker json`() {
        val raw = """
            {"title":"  Conjunto buzo verde con osito  ","description":"Súper suave y cómodo para todos los días.","model":"llama-4"}
        """.trimIndent()
        val parsed = GarmentAiParser.parseResponseJson(raw)
        assertNotNull(parsed)
        assertEquals("Conjunto buzo verde con osito", parsed!!.title)
        assertEquals("Súper suave y cómodo para todos los días.", parsed.description)
    }

    @Test
    fun `returns null when json has empty fields or is malformed`() {
        assertNull(GarmentAiParser.parseResponseJson(""))
        assertNull(GarmentAiParser.parseResponseJson("not json"))
        assertNull(GarmentAiParser.parseResponseJson("""{"title":"   ","description":""}"""))
    }

    @Test
    fun `decodes unicode and quote escapes in spanish copy`() {
        val raw = """{"title":"Pantal\u00f3n \"Osito\"","description":"Algod\u00f3n suave\ny fresco."}"""
        val parsed = GarmentAiParser.parseResponseJson(raw)
        assertNotNull(parsed)
        assertEquals("Pantalón \"Osito\"", parsed!!.title)
        assertEquals("Algodón suave y fresco.", parsed.description)
    }

    @Test
    fun `normalizes whitespace and caps overly long values`() {
        val longTitle = "A".repeat(120)
        val longDesc = "B".repeat(300)
        val parsed = GarmentAiParser.parseResponseJson("""{"title":"$longTitle","description":"$longDesc"}""")
        assertNotNull(parsed)
        assertEquals(70, parsed!!.title.length)
        assertEquals(220, parsed.description.length)
    }
}

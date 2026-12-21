package com.tiendakids.studiocam.domain.share

import com.tiendakids.studiocam.domain.model.PhotoMetadata
import com.tiendakids.studiocam.domain.model.PresetId
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsAppCaptionBuilderTest {
    @Test
    fun `builds warm sales caption with regular Soles price`() {
        val text = WhatsAppCaptionBuilder.build(
            ShareCaptionInput(
                storeName = "Nube Kids",
                metadata = PhotoMetadata(
                    productTitle = "Conjunto Osito",
                    sizeRange = "Tallas 2 al 8",
                    regularPrice = "49.90",
                    preset = PresetId.BOUTIQUE_PASTEL,
                ),
            ),
        )
        assertTrue(text.contains("Nube Kids"))
        assertTrue(text.contains("Tallas 2 al 8"))
        assertTrue(text.contains("S/ 49.90"))
        assertTrue(text.contains("separar tu talla"))
    }

    @Test
    fun `uses festive greeting for Christmas and New Year presets`() {
        val xmas = WhatsAppCaptionBuilder.build(
            ShareCaptionInput("Nube Kids", PhotoMetadata(preset = PresetId.NAV_PINO_MADERA)),
        )
        val ny = WhatsAppCaptionBuilder.build(
            ShareCaptionInput("Nube Kids", PhotoMetadata(preset = PresetId.NY_AMARILLO_SUERTE)),
        )
        assertTrue(xmas.contains("Navidad"))
        assertTrue(ny.contains("Año Nuevo"))
    }

    @Test
    fun `omits garment title line when left empty by default`() {
        val text = WhatsAppCaptionBuilder.build(
            ShareCaptionInput("Nube Kids", PhotoMetadata(regularPrice = "39.90")),
        )
        assertTrue(!text.contains("Conjunto Algodón"))
        assertTrue(!text.contains("👕"))
    }

    @Test
    fun `includes ai description when present and omits it when blank`() {
        val withDesc = WhatsAppCaptionBuilder.build(
            ShareCaptionInput(
                storeName = "Nube Kids",
                metadata = PhotoMetadata(
                    productTitle = "Vestido floral rosa",
                    aiDescription = "Fresco, cómodo y con lindo estampado de flores para cualquier ocasión.",
                    regularPrice = "55.00",
                ),
            ),
        )
        assertTrue(withDesc.contains("👕 *Vestido floral rosa*"))
        assertTrue(withDesc.contains("💬 Fresco, cómodo y con lindo estampado de flores"))

        val withoutDesc = WhatsAppCaptionBuilder.build(
            ShareCaptionInput("Nube Kids", PhotoMetadata(regularPrice = "55.00")),
        )
        assertTrue(!withoutDesc.contains("💬"))
    }

    @Test
    fun `formats WhatsApp strikethrough and bold for offer prices`() {
        val text = WhatsAppCaptionBuilder.build(
            ShareCaptionInput(
                storeName = "Mimo Kids",
                metadata = PhotoMetadata(
                    sizeRange = "Tallas 4 al 12",
                    regularPrice = "59.90",
                    offerPrice = "45.00",
                    preset = PresetId.BOUTIQUE_PASTEL,
                ),
            ),
        )
        assertTrue(text.contains("~S/ 59.90~"))
        assertTrue(text.contains("*Ahora: S/ 45.00*"))
        assertTrue(text.contains("OFERTA ESPECIAL"))
    }
}

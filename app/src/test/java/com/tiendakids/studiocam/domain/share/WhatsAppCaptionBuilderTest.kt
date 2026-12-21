package com.tiendakids.studiocam.domain.share

import com.tiendakids.studiocam.domain.model.PhotoMetadata
import com.tiendakids.studiocam.domain.model.PresetId
import com.tiendakids.studiocam.domain.model.SavedPhotoProject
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
    fun `uses single unified garment description without duplicating title`() {
        val withDesc = WhatsAppCaptionBuilder.build(
            ShareCaptionInput(
                storeName = "Nube Kids",
                metadata = PhotoMetadata(
                    productTitle = "Legacy Title",
                    aiDescription = "Vestido floral rosa súper fresco y cómodo para cualquier ocasión.",
                    regularPrice = "55.00",
                ),
            ),
        )
        assertTrue(withDesc.contains("👕 Vestido floral rosa súper fresco"))
        assertTrue(!withDesc.contains("Legacy Title"))
        assertTrue(!withDesc.contains("💬"))

        val legacyOnly = WhatsAppCaptionBuilder.build(
            ShareCaptionInput("Nube Kids", PhotoMetadata(productTitle = "Pijama dinosaurio", regularPrice = "42.00")),
        )
        assertTrue(legacyOnly.contains("👕 Pijama dinosaurio"))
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

    @Test
    fun `builds catalog summary caption when sharing an entire folder`() {
        val projects = listOf(
            SavedPhotoProject(
                id = "1",
                createdAtMillis = 1L,
                metadata = PhotoMetadata(
                    aiDescription = "Conjunto osito menta",
                    sizeRange = "Tallas 2 al 8",
                    regularPrice = "59.90",
                ),
                renderedPath = "/tmp/1.jpg",
                cutoutPath = "/tmp/1.png",
                folderId = "nav",
            ),
            SavedPhotoProject(
                id = "2",
                createdAtMillis = 2L,
                metadata = PhotoMetadata(
                    aiDescription = "Vestido rojo navidad",
                    sizeRange = "Tallas 4 al 10",
                    regularPrice = "75.00",
                    offerPrice = "62.00",
                ),
                renderedPath = "/tmp/2.jpg",
                cutoutPath = "/tmp/2.png",
                folderId = "nav",
            ),
        )
        val summary = WhatsAppCaptionBuilder.buildFolderSummary(
            FolderCaptionInput(
                storeName = "Nube Kids",
                folderName = "Navidad",
                projects = projects,
            ),
        )
        assertTrue(summary.contains("Catálogo Navidad — Nube Kids"))
        assertTrue(summary.contains("2 modelitos"))
        assertTrue(summary.contains("Conjunto osito menta"))
        assertTrue(summary.contains("*S/ 62.00*"))
    }
}

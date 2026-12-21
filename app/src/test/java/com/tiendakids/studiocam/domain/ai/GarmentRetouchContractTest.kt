package com.tiendakids.studiocam.domain.ai

import com.tiendakids.studiocam.domain.model.PhotoMetadata
import com.tiendakids.studiocam.domain.model.PresetId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class GarmentRetouchContractTest {

    @Test
    fun `stage signature ignores price, sizes, badge, and description changes`() {
        val base = PhotoMetadata(preset = PresetId.LINO_LISO_MADERA, regularPrice = "49.90", sizeRange = "Tallas 2 al 8")
        val editedOverlay = base.copy(
            regularPrice = "59.90",
            offerPrice = "45.00",
            sizeRange = "Tallas 4 al 12",
            badgeText = "OFERTA",
            aiDescription = "Conjunto algodón suave",
        )
        assertEquals(RetouchStageSignature.from(base), RetouchStageSignature.from(editedOverlay))
    }

    @Test
    fun `stage signature changes when preset or garment scale changes`() {
        val base = PhotoMetadata(preset = PresetId.LINO_LISO_MADERA, productScale = 1.0f)
        assertNotEquals(
            RetouchStageSignature.from(base),
            RetouchStageSignature.from(base.copy(preset = PresetId.BOUTIQUE_PASTEL)),
        )
        assertNotEquals(
            RetouchStageSignature.from(base),
            RetouchStageSignature.from(base.copy(productScale = 1.2f)),
        )
    }

    @Test
    fun `classifies http error codes for quota, safety flag, and generic errors`() {
        assertEquals(RetouchFailureReason.DAILY_QUOTA_REACHED, RetouchResponseClassifier.classifyHttpError(429))
        assertEquals(RetouchFailureReason.CONTENT_FLAGGED, RetouchResponseClassifier.classifyHttpError(422))
        assertEquals(RetouchFailureReason.UNAVAILABLE, RetouchResponseClassifier.classifyHttpError(502))
    }
}

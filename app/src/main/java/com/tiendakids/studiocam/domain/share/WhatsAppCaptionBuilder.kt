package com.tiendakids.studiocam.domain.share

import com.tiendakids.studiocam.domain.model.PhotoMetadata
import com.tiendakids.studiocam.domain.model.PresetCatalog
import com.tiendakids.studiocam.domain.model.PresetCategory
import com.tiendakids.studiocam.domain.model.PriceFormatter

data class ShareCaptionInput(
    val storeName: String,
    val metadata: PhotoMetadata,
)

object WhatsAppCaptionBuilder {
    fun build(input: ShareCaptionInput): String {
        val store = input.storeName.trim().ifEmpty { "nuestra tienda" }
        val meta = input.metadata
        val category = PresetCatalog.byId(meta.preset).category
        val price = PriceFormatter.resolve(meta.regularPrice, meta.offerPrice)
        val lines = mutableListOf<String>()

        lines.add(buildGreeting(store, category, price.isOffer))

        val title = meta.productTitle.trim()
        if (title.isNotEmpty()) {
            lines.add("👕 *$title*")
        }

        val description = meta.aiDescription.trim()
        if (description.isNotEmpty()) {
            lines.add("💬 $description")
        }

        val sizes = meta.sizeRange.trim()
        if (sizes.isNotEmpty()) {
            lines.add("📏 Disponibles: $sizes")
        }

        when {
            price.strikethroughPrice != null && price.mainPrice != null -> {
                lines.add("🏷️ Antes: ~${price.strikethroughPrice}~")
                lines.add("🔥 *Ahora: ${price.mainPrice}*")
            }
            price.mainPrice != null && price.isOffer -> {
                lines.add("🔥 *Precio oferta: ${price.mainPrice}*")
            }
            price.mainPrice != null -> {
                lines.add("💛 *Precio: ${price.mainPrice}*")
            }
        }

        lines.add("")
        lines.add(buildClosingCallToAction(category, price.isOffer))
        return lines.joinToString("\n")
    }

    private fun buildGreeting(store: String, category: PresetCategory, isOffer: Boolean): String =
        when {
            isOffer -> "🎉 *¡OFERTA ESPECIAL en $store!* 🎉"
            category == PresetCategory.CHRISTMAS -> "🎄 *¡Especial de Navidad en $store!* ✨"
            category == PresetCategory.NEW_YEAR -> "✨ *¡Listos para Año Nuevo en $store!* 🥂"
            else -> "✨ *¡Mira esta lindura de $store!* ✨"
        }

    private fun buildClosingCallToAction(category: PresetCategory, isOffer: Boolean): String =
        when {
            isOffer -> "📲 ¡Aprovecha y separa tu talla por aquí antes que se agoten!"
            category == PresetCategory.CHRISTMAS -> "🎁 ¡Ideal para estas fiestas! Escríbenos para separar tu talla."
            category == PresetCategory.NEW_YEAR -> "🌟 ¡Separa tu talla hoy y recibe el año estrenando!"
            else -> "📲 ¡Escríbenos para separar tu talla o consultar stock, con gusto te atendemos!"
        }
}

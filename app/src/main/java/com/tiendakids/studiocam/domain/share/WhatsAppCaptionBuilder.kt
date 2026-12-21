package com.tiendakids.studiocam.domain.share

import com.tiendakids.studiocam.domain.model.PhotoMetadata
import com.tiendakids.studiocam.domain.model.PresetCatalog
import com.tiendakids.studiocam.domain.model.PresetCategory
import com.tiendakids.studiocam.domain.model.PriceFormatter
import com.tiendakids.studiocam.domain.model.SavedPhotoProject

data class ShareCaptionInput(
    val storeName: String,
    val metadata: PhotoMetadata,
)

data class FolderCaptionInput(
    val storeName: String,
    val folderName: String?,
    val projects: List<SavedPhotoProject>,
)

object WhatsAppCaptionBuilder {
    fun build(input: ShareCaptionInput): String {
        val store = input.storeName.trim().ifEmpty { "nuestra tienda" }
        val meta = input.metadata
        val category = PresetCatalog.byId(meta.preset).category
        val price = PriceFormatter.resolve(meta.regularPrice, meta.offerPrice)
        val lines = mutableListOf<String>()

        lines.add(buildGreeting(store, category, price.isOffer))

        val garmentDescription = meta.aiDescription.trim().ifEmpty { meta.productTitle.trim() }
        if (garmentDescription.isNotEmpty()) {
            lines.add("👕 $garmentDescription")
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

    fun buildFolderSummary(input: FolderCaptionInput): String {
        val store = input.storeName.trim().ifEmpty { "nuestra tienda" }
        val folder = input.folderName?.trim().orEmpty()
        val lines = mutableListOf<String>()

        val header = if (folder.isNotEmpty()) {
            "✨ *Catálogo $folder — $store* ✨"
        } else {
            "✨ *Catálogo de $store* ✨"
        }
        lines.add(header)
        lines.add("📸 Te compartimos ${input.projects.size} modelitos disponibles:")
        lines.add("")

        val maxListed = 15
        input.projects.take(maxListed).forEachIndexed { idx, project ->
            val meta = project.metadata
            val label = meta.aiDescription.trim()
                .ifEmpty { meta.productTitle.trim() }
                .ifEmpty { PresetCatalog.byId(meta.preset).displayName }
                .take(75)
            val price = PriceFormatter.resolve(meta.regularPrice, meta.offerPrice)
            val parts = buildList {
                add(label)
                meta.sizeRange.trim().takeIf { it.isNotEmpty() }?.let { add(it) }
                price.mainPrice?.let { add("*$it*") }
            }
            lines.add("${idx + 1}. ${parts.joinToString(" • ")}")
        }

        val remaining = input.projects.size - maxListed
        if (remaining > 0) {
            lines.add("… y $remaining modelitos más en las fotos.")
        }

        lines.add("")
        lines.add("📲 ¡Escríbenos con la foto que te gustó para separar tu talla!")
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

package com.tiendakids.studiocam.domain.model

data class PriceDisplayModel(
    val strikethroughPrice: String?,
    val mainPrice: String?,
    val isOffer: Boolean,
)

object PriceFormatter {
    private val prefixRegex = Regex("^(?i)(s\\s*/\\s*|\\$\\s*)+")

    fun formatSoles(raw: String): String {
        val cleaned = raw.trim().replace(prefixRegex, "").trim()
        if (cleaned.isEmpty()) return ""
        return "S/ $cleaned"
    }

    fun resolve(regularRaw: String, offerRaw: String): PriceDisplayModel {
        val regular = formatSoles(regularRaw)
        val offer = formatSoles(offerRaw)

        if (regular.isNotEmpty() && offer.isNotEmpty()) {
            return PriceDisplayModel(
                strikethroughPrice = regular,
                mainPrice = offer,
                isOffer = true,
            )
        }
        if (offer.isNotEmpty()) {
            return PriceDisplayModel(
                strikethroughPrice = null,
                mainPrice = offer,
                isOffer = true,
            )
        }
        if (regular.isNotEmpty()) {
            return PriceDisplayModel(
                strikethroughPrice = null,
                mainPrice = regular,
                isOffer = false,
            )
        }
        return PriceDisplayModel(strikethroughPrice = null, mainPrice = null, isOffer = false)
    }
}

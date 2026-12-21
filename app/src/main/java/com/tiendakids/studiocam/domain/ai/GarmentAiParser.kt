package com.tiendakids.studiocam.domain.ai

data class GarmentAiSuggestion(
    val title: String,
    val description: String,
)

sealed interface GarmentAiResult {
    data class Success(val suggestion: GarmentAiSuggestion) : GarmentAiResult
    data object NoInternet : GarmentAiResult
    data object Unavailable : GarmentAiResult
}

object GarmentAiParser {
    private const val MAX_TITLE_CHARS = 70
    private const val MAX_DESCRIPTION_CHARS = 220

    fun parseResponseJson(rawJson: String): GarmentAiSuggestion? {
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) return null
        val title = sanitize(extractJsonStringField(trimmed, "title"), MAX_TITLE_CHARS)
        val description = sanitize(extractJsonStringField(trimmed, "description"), MAX_DESCRIPTION_CHARS)
        if (title.isEmpty() && description.isEmpty()) return null
        return GarmentAiSuggestion(title = title, description = description)
    }

    private fun extractJsonStringField(json: String, fieldName: String): String {
        val pattern = Regex(""""$fieldName"\s*:\s*"((?:\\.|[^"\\])*)"""")
        val rawValue = pattern.find(json)?.groupValues?.getOrNull(1) ?: return ""
        return unescapeJsonString(rawValue)
    }

    private fun unescapeJsonString(raw: String): String {
        val out = StringBuilder(raw.length)
        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            if (ch != '\\' || i + 1 >= raw.length) {
                out.append(ch)
                i++
                continue
            }
            val next = raw[i + 1]
            when (next) {
                '"', '\\', '/' -> { out.append(next); i += 2 }
                'n', 'r', 't' -> { out.append(' '); i += 2 }
                'u' -> {
                    val hex = raw.substring(i + 2, minOf(i + 6, raw.length))
                    val code = hex.toIntOrNull(16)
                    if (code != null && hex.length == 4) {
                        out.append(code.toChar())
                        i += 6
                    } else {
                        out.append(next)
                        i += 2
                    }
                }
                else -> { out.append(next); i += 2 }
            }
        }
        return out.toString()
    }

    private fun sanitize(input: String, maxChars: Int): String =
        input
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(maxChars)
            .trim()
}

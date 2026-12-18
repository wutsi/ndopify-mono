package com.wutsi.ndopify.onboarding.server.conversation

import java.text.Normalizer

/**
 * The optional key facts parsed from one free-text answer. [rooms] is the room count as its decimal string (the
 * mandate's format, ex: `"3"`); [bathrooms] may be zero; [area] is in square metres. A fact the text did not mention
 * is null.
 */
data class Facts(val rooms: String?, val bathrooms: Int?, val area: Int?)

/**
 * Parses the key-facts answer ("3 pièces, 2 salles de bain, 120 m²") case-, space- and accent-tolerantly. Recognises
 * positive room counts (`N pièce(s)`/`N chambre(s)`), non-negative bathroom counts (`N salle(s) de bain`/`N salle(s)
 * d'eau`) and positive areas (`N m²`/`N m2`/`N mètre(s) carré(s)`), in any order. Returns null when none of the
 * three is recognised.
 */
object OnboardingFactsParser {
    private val SPACES = Regex("[\\s\\u00A0\\u202F]+")
    private val ACCENTS = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val ROOMS = Regex("(\\d+)\\s*(?:pieces?|chambres?)\\b")
    private val BATHROOMS = listOf(
        Regex("(\\d+)\\s*salles?\\s+de\\s+bains?\\b"),
        Regex("(\\d+)\\s*salles?\\s+d'?eaux?\\b"),
    )
    private val AREA = Regex("(\\d+)\\s*(?:m2|metres?\\s+carres?)\\b")

    fun parse(text: String): Facts? {
        val normalized = normalize(text)
        if (normalized.isEmpty()) return null
        val rooms = ROOMS.find(normalized)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it > 0 }?.toString()
        val bathrooms = BATHROOMS.firstNotNullOfOrNull { regex ->
            regex.find(normalized)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it >= 0 }
        }
        val area = AREA.find(normalized)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it > 0 }
        if (rooms == null && bathrooms == null && area == null) return null
        return Facts(rooms, bathrooms, area)
    }

    private fun normalize(text: String): String =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(ACCENTS, "")
            .replace(SPACES, " ")
            .replace("²", "2")
            .replace("’", "'")
            .trim()
}

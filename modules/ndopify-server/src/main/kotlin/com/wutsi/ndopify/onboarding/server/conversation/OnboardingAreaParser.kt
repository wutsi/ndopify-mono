package com.wutsi.ndopify.onboarding.server.conversation

/**
 * Parses the area answer of the key-facts question as a positive whole number of square metres. Accepts digits with
 * optional spaces or thousands separators (spaces, NBSP/NNBSP, `.`, `,` or `'` in groups of three) and an optional
 * trailing `m²` or `m2` (case-insensitive), which is stripped; zero, negatives, fractions, letters and values outside
 * the `Int` range return null.
 */
object OnboardingAreaParser {
    private val SPACES = Regex("[\\s\\u00A0\\u202F]+")
    private val UNIT = Regex("(?i)\\s*m(?:²|2)$")
    private val PLAIN = Regex("^\\d+$")
    private val GROUPED = Regex("^\\d{1,3}(?:[ .,'][0-9]{3})+$")

    fun parse(text: String): Int? {
        val normalized = text.replace(SPACES, " ").trim()
        if (normalized.isEmpty()) return null
        val number = normalized.replace(UNIT, "").trim()
        val digits = when {
            PLAIN.matches(number) -> number
            GROUPED.matches(number) -> number.filter { it in '0'..'9' }
            else -> return null
        }
        return digits.toIntOrNull()?.takeIf { it > 0 }
    }
}

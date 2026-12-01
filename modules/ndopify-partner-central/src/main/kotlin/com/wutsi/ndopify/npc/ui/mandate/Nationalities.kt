package com.wutsi.ndopify.npc.ui.mandate

import java.text.Collator
import java.util.Locale

/**
 * The customer's nationality (#448), as both wizards ask it and the mandate pages show it: an ISO 3166-1 alpha-2
 * code (`Locale.getISOCountries()`) named in French (`Locale.FRENCH` display names). The one list of the selects —
 * the tenant's country first, when it is a known code, then every other country by its French name in French
 * collation — and the one « Indiquez votre nationalité. » error. No countries table nor endpoint.
 *
 * Expat is ndopify-server's rule (`Mandate.expat` / `MandateSummary.expat`), never recomputed here.
 */
object Nationalities {
    const val ERROR = "Indiquez votre nationalité."

    data class Option(
        val code: String,
        val name: String,
    )

    private val CODES: Set<String> = Locale.getISOCountries().toSet()

    /** Every country, sorted by its French name in French collation. */
    private val SORTED: List<Option> = run {
        val collator = Collator.getInstance(Locale.FRENCH)
        CODES
            .map { Option(it, Locale.of("", it).getDisplayCountry(Locale.FRENCH)) }
            .sortedWith { a, b -> collator.compare(a.name, b.name) }
    }

    private val NAMES: Map<String, String> = SORTED.associate { it.code to it.name }

    /** The select's options: the tenant's country first (when known), then the others in French order. */
    fun options(tenantCountry: String?): List<Option> {
        val first = normalize(tenantCountry)?.takeIf { it in CODES } ?: return SORTED
        return SORTED.filter { it.code == first } + SORTED.filter { it.code != first }
    }

    /** The French name of a code, or null for null, blank or unknown. */
    fun name(code: String?): String? = normalize(code)?.let { NAMES[it] }

    /** The code trimmed and upper-cased, or null when blank. */
    fun normalize(value: String?): String? = value?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }

    /** « Indiquez votre nationalité. » for a missing or unknown code, otherwise null. */
    fun error(value: String?): String? = if (name(value) == null) ERROR else null
}

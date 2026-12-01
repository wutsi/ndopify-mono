package com.wutsi.ndopify.mandate.server.service

import java.util.Locale

/**
 * The customer's nationality on a mandate: an ISO 3166-1 alpha-2 code (`Locale.getISOCountries()`), stored on the
 * mandate only, never on the customer. Being an expat is derived from it and never stored: a known nationality that
 * isn't the tenant's country.
 */
object MandateNationality {
    private val CODES: Set<String> = Locale.getISOCountries().toSet()

    /**
     * The code trimmed and upper-cased, or null for a missing or blank value. Throws [IllegalArgumentException] for a
     * value that isn't an ISO 3166-1 alpha-2 code (ex: `XX`, `FRA`).
     */
    fun normalize(value: String?): String? {
        val code = value?.trim()?.uppercase(Locale.ROOT)?.ifEmpty { null } ?: return null
        require(code in CODES) { "Unknown country code" } // Never the value itself: it is personal data
        return code
    }

    /**
     * True only when both are known codes and differ, ignoring case: a tenant with no country calls nobody an expat.
     */
    fun isExpat(nationality: String?, tenantCountry: String?): Boolean {
        val code = nationality?.trim()?.uppercase(Locale.ROOT)?.takeIf { it in CODES } ?: return false
        val country = tenantCountry?.trim()?.uppercase(Locale.ROOT)?.takeIf { it in CODES } ?: return false
        return code != country
    }
}

package com.wutsi.ndopify.npc.ui.listing

/**
 * The months of a rental's terms, shared by the wizards, the mandate edit page and the listing's *Loyer et conditions*.
 *
 * - A caution or an advance ([MONTHS]) is optional: "none" is null (0 is a legacy value, read as none), not a month.
 * - A rental mandate's lease term ([LEASE_MONTHS]) is required and capped at 12 months (#445): *Trouver un bien*,
 *   *Proposer un bien* and the mandate edit page all refuse a missing or out-of-range term ([leaseTerm]).
 * - A listing's lease term ([LISTING_LEASE_TERMS]) stays optional and also offers 24 and 36 months, so the term a
 *   listing inherits from its mandate is always one of its choices.
 */
object RentalTerms {
    const val MIN_MONTHS = 1
    const val MAX_MONTHS = 24
    const val MAX_LEASE_MONTHS = 12

    /** The months a caution or an advance form offers, one by one. */
    val MONTHS: IntRange = MIN_MONTHS..MAX_MONTHS

    /** A rental mandate's lease terms, one by one. */
    val LEASE_MONTHS: IntRange = MIN_MONTHS..MAX_LEASE_MONTHS

    /** A listing's lease terms: a mandate's, plus the long leases. */
    val LISTING_LEASE_TERMS: List<Int> = LEASE_MONTHS.toList() + listOf(24, 36)

    /** The error of a rental mandate's lease term: null when it is one of [LEASE_MONTHS]; a missing term fails. */
    fun leaseTerm(value: Int?): String? = if (value != null && value in LEASE_MONTHS) null else "Indiquez la durée du bail."

    /** A posted number of months: null when blank or not a whole number, which [leaseTerm] then refuses. */
    fun parseMonths(value: String?): Int? = value?.trim()?.toIntOrNull()

    /** The wizards' review line of a lease term. */
    fun leaseTermLabel(months: Int): String = "Bail de $months mois"
}

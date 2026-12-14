package com.wutsi.ndopify.npc.ui.performance

import com.wutsi.ndopify.listing.dto.ListingType

/**
 * The French copy shared by *Ma performance* and the agent profile's compact *Performance* section: headings,
 * period labels, metric labels and definitions, and type labels. Status messages live only in
 * `templates/fragments/performance-states.html`.
 */
object PerformanceCopy {
    const val OWN_HEADING = "Ma performance"
    const val PEER_HEADING = "Performance"
    const val PERIOD_12_MONTHS = "12 derniers mois"
    const val PERIOD_ALL_TIME = "Tout le temps"
    const val RATE_ACCEPTANCE = "Taux d'acceptation"
    const val RATE_CONVERSION = "Taux de conversion"
    const val RATE_CANCELLATION = "Taux d'annulation"
    const val RATE_VISIT = "Taux de visite réalisée"
    const val DEFINITION_ACCEPTANCE = "Acceptées sur offres répondues"
    const val DEFINITION_CONVERSION = "Clôturés sur mandats pris en charge"
    const val DEFINITION_CANCELLATION = "Annulés sur mandats pris en charge"
    const val DEFINITION_VISIT = "Visites réalisées sur visites attribuées"
    const val CLOSED_MANDATES = "Mandats clôturés"
    const val COMPLETED_VISITS = "Visites réalisées"
    const val MANDATES_TAKEN_ON = "Mandats pris en charge"
    const val IN_PROGRESS = "En cours"
    const val CANCELLED = "Annulés"
    const val CLOSED = "Clôturés"
    const val TOTAL_RENTAL = "Total des locations"
    const val TOTAL_SALE = "Total des ventes"

    /** "Location" for `RENTAL`, "Vente" for `SALE`, and the type's own name for any other value. */
    fun listingTypeLabel(type: ListingType): String =
        when (type) {
            ListingType.RENTAL -> "Location"
            ListingType.SALE -> "Vente"
            else -> type.name
        }

    /** "Total des locations" for `RENTAL`, "Total des ventes" for `SALE`, and the type's own name otherwise. */
    fun totalLabel(type: ListingType): String =
        when (type) {
            ListingType.RENTAL -> TOTAL_RENTAL
            ListingType.SALE -> TOTAL_SALE
            else -> type.name
        }
}

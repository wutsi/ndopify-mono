package com.wutsi.ndopify.npc.ui.performance

import com.wutsi.ndopify.listing.dto.ListingType

/**
 * The French copy shared by *Ma performance* and the agent profile's compact *Performance* section: headings,
 * period labels, metric labels and definitions, type labels and the empty/unavailable messages.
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
    const val NO_ACTIVITY = "Aucune activité"
    const val EMPTY_PERIOD = "Pas encore d'activité sur cette période"
    const val EMPTY_PERIOD_LINE =
        "Les statistiques apparaissent après avoir accepté et clos des mandats et réalisé des visites."
    const val UNAVAILABLE = "Performance indisponible pour le moment. Réessayez plus tard."
    const val RETRY = "Réessayer"

    /** "Location" for `RENTAL`, "Vente" for `SALE`, and the type's own name for any other value. */
    fun listingTypeLabel(type: ListingType): String =
        when (type) {
            ListingType.RENTAL -> "Location"
            ListingType.SALE -> "Vente"
            else -> type.name
        }
}

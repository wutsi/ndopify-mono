package com.wutsi.ndopify.offer.dto

/**
 * Why A declared an accepted deal *Sans suite*, among the approved confirmation's four reasons. [UNKNOWN] is what an
 * offer that never fell through reads: the server never accepts it as a declaration.
 */
enum class OfferFallThroughReason {
    UNKNOWN,

    /** The buyer's financing was declined: *Le financement de l'acheteur est refusé*. */
    FINANCING_DECLINED,

    /** The buyer withdrew: *Le client renonce*. */
    BUYER_WITHDRAWS,

    /** The property is no longer available: *Le bien n'est plus disponible*. */
    PROPERTY_UNAVAILABLE,

    /** Another reason, the declaration's *Précisions* say which: *Autre*. */
    OTHER,
}

package com.wutsi.ndopify.offer.dto

import jakarta.validation.constraints.Size

/**
 * The listing's agent declares the owner's refusal on his behalf, at the version he read, with the reason the owner
 * gave. [reason] is refused when [OfferRefusalReason.UNKNOWN]; [comment] is the *Précisions* shown to the search agent
 * only.
 */
data class RelayOfferRefusalRequest(
    val version: Long = 0,
    val reason: OfferRefusalReason = OfferRefusalReason.UNKNOWN,
    @get:Size(max = 1000) val comment: String? = null,
)

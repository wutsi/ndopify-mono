package com.wutsi.ndopify.offer.dto

import jakarta.validation.constraints.Size

/**
 * A's declaration that the deal of an offer the owner accepted fell through: both mandates return to approved and the
 * listing takes offers again. It is A's own declaration, never the buyer's or the owner's answer.
 *
 * [version] is the offer version the confirmation was rendered with; a stale one is refused
 * (`OFFER_VERSION_CONFLICT`) rather than ending a deal the agent did not see. [reason] is required
 * ([OfferFallThroughReason.UNKNOWN] is refused), [comment] is the optional *Précisions*, 1 000 characters at most.
 */
data class FallThroughOfferRequest(
    val version: Long = 0,
    val reason: OfferFallThroughReason = OfferFallThroughReason.UNKNOWN,
    @get:Size(max = 1000) val comment: String? = null,
)

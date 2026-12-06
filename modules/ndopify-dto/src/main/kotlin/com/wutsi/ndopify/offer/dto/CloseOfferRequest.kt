package com.wutsi.ndopify.offer.dto

/**
 * Closes an accepted offer at its frozen price: both mandates of the deal close together on the offer.
 *
 * [version] is the offer version the confirmation was rendered with; a stale one is refused
 * (`OFFER_VERSION_CONFLICT`) rather than closing terms the agent did not see.
 */
data class CloseOfferRequest(
    val version: Long = 0,
)

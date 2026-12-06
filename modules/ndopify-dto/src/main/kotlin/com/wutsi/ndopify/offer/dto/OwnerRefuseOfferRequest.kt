package com.wutsi.ndopify.offer.dto

import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size

/**
 * The owner's refusal of the offer behind his link, with the evidence the portal saw, the reason he gave and his
 * optional *Précisions* shown to the agents only. [contentHash] is [Offer.contentHash] as he was shown it: a mismatch
 * means the offer is no longer what he read.
 */
data class OwnerRefuseOfferRequest(
    @get:NotEmpty val contentHash: String = "",
    @get:NotEmpty @get:Size(max = 45) val ipAddress: String = "",
    @get:Size(max = 1024) val userAgent: String? = null,
    val reason: OfferRefusalReason = OfferRefusalReason.UNKNOWN,
    @get:Size(max = 1000) val comment: String? = null,
)

package com.wutsi.ndopify.offer.dto

import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size

/**
 * The buyer's signature of the offer behind his link, with the evidence the portal saw. [contentHash] is
 * [Offer.contentHash] as the buyer was shown it: a mismatch means the offer is no longer what he read.
 */
data class SignOfferRequest(
    @get:NotEmpty val contentHash: String = "",
    // IPv4 or IPv6 address, as T_OFFER_SIGNATURE.ip_address VARCHAR(45)
    @get:NotEmpty @get:Size(max = 45) val ipAddress: String = "",
    @get:Size(max = 1024) val userAgent: String? = null,
)

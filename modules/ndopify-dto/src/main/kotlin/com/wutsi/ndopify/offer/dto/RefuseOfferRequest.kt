package com.wutsi.ndopify.offer.dto

import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size

/**
 * The buyer's refusal of the offer behind his link, with the evidence the portal saw and his optional *Précisions*,
 * shown to his agent only.
 */
data class RefuseOfferRequest(
    @get:NotEmpty val contentHash: String = "",
    @get:NotEmpty @get:Size(max = 45) val ipAddress: String = "",
    @get:Size(max = 1024) val userAgent: String? = null,
    @get:Size(max = 500) val comment: String? = null,
)

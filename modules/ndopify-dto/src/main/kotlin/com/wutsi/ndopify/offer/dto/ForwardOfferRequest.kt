package com.wutsi.ndopify.offer.dto

/** The search agent hands the buyer-signed offer to the listing's agent, at the version she read. */
data class ForwardOfferRequest(
    val version: Long = 0,
)

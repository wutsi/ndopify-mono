package com.wutsi.ndopify.offer.dto

/** Sends a DRAFT offer to the buyer, at the version the agent read it. */
data class SendOfferRequest(
    val version: Long = 0,
)

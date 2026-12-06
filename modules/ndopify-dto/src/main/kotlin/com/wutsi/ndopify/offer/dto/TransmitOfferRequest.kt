package com.wutsi.ndopify.offer.dto

/** The listing's agent transmits the offer he received to the owner, at the version he read. */
data class TransmitOfferRequest(
    val version: Long = 0,
)

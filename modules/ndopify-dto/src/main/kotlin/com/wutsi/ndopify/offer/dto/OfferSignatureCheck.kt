package com.wutsi.ndopify.offer.dto

import java.util.Date

/** What the public check of a buyer's signature shows: never the terms, the figures nor a link to the offer. */
data class OfferSignatureCheck(
    val offerNumber: String = "",
    val legalName: String = "",
    val signedAt: Date = Date(),
)

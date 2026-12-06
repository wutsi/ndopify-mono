package com.wutsi.ndopify.offer.dto

/** Who answered an offer. */
enum class OfferSignatureRole {
    UNKNOWN,

    /** The search mandate's customer. */
    BUYER,

    /** The listing mandate's customer, the owner. */
    OWNER,
}

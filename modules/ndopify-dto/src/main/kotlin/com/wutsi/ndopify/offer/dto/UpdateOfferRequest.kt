package com.wutsi.ndopify.offer.dto

/**
 * The offer's terms and announcement, with the version it was read at. No mandate, match nor listing: the property
 * never changes, only the terms, the comment and the documents do.
 */
data class UpdateOfferRequest(
    val version: Long = 0,
    val price: Long = 0,
    val advanceRent: Int? = null,
    val securityDeposit: Int? = null,
    val leaseTerm: Int? = null,
    val earnestMoney: Long? = null,
    val comment: String? = null,
    val documentIds: List<Long> = emptyList(),
)

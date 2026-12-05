package com.wutsi.ndopify.offer.dto

/**
 * The accepted match the offer starts from; the server derives its listing, never a client-sent one. The property is
 * that match's listing, so it cannot change once the offer exists.
 */
data class CreateOfferRequest(
    val mandateId: Long = -1,
    val matchId: Long = -1,
    val price: Long = 0,
    val advanceRent: Int? = null,
    val securityDeposit: Int? = null,
    val leaseTerm: Int? = null,
    val earnestMoney: Long? = null,
    val comment: String? = null,
    val documentIds: List<Long> = emptyList(),
)

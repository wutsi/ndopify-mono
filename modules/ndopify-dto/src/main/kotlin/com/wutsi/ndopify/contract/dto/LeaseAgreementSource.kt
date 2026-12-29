package com.wutsi.ndopify.contract.dto

import com.wutsi.ndopify.refdata.dto.Money

/**
 * The read-only facts a Lease agreement's form and page show, derived by the server from the listing mandate and its
 * current accepted Offer: the Owner, the Renter and the listing Agent with their contact details, the Property's
 * rent, advance rent, security deposit and lease term, and the Offer's number. Only the listing Agent reads it.
 */
data class LeaseAgreementSource(
    val mandateId: Long = -1,
    val offerId: Long = -1,
    val offerNumber: String = "",
    val owner: LeaseParty = LeaseParty(),
    val renter: LeaseParty = LeaseParty(),
    val agent: LeaseParty = LeaseParty(),
    val rent: Money = Money(),
    val advanceRent: Int? = null,
    val securityDeposit: Int? = null,
    val leaseTerm: Int? = null,
)

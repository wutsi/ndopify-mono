package com.wutsi.ndopify.contract.dto

/**
 * The Lease agreement read of a listing mandate or of a Lease agreement: its [contract] (null when the accepted Offer
 * has none yet) and the [source] facts the form and the page show.
 */
data class GetLeaseAgreementResponse(
    val contract: Contract? = null,
    val source: LeaseAgreementSource = LeaseAgreementSource(),
)

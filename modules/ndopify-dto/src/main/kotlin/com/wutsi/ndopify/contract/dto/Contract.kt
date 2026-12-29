package com.wutsi.ndopify.contract.dto

import java.util.Date

data class Contract(
    val id: String = "",
    val number: String = "",
    val type: ContractType = ContractType.UNKNOWN,
    val status: ContractStatus = ContractStatus.UNKNOWN,
    val contentUrl: String? = null,
    val signedContentUrl: String? = null, // The signed PDF, once all parties signed
    val parties: List<ContractParty> = emptyList(),
    val createdAt: Date = Date(),
    val durationMonths: Int = 0,

    // The auto-renewal option chosen at send, off by default (PRD-007)
    val autoRenewal: Boolean = false,

    // The past renewals, oldest first; empty until the contract renews at an end date (PRD-007)
    val renewalHistory: List<ContractRenewal> = emptyList(),

    // True when the contract can no longer renew: its mandate is closed or cancelled, or the contract is cancelled.
    // Derived by the server, never stored (PRD-007)
    val renewalEnded: Boolean = false,

    // The success commission, in % of the base the contract states: the final sale price, or the lease's total rent
    // over its signed duration (1..20, two decimals at most). Null on a legacy rental row
    val commissionRate: Double? = null,
    val signatureRequestedAt: Date? = null, // When the signature was last requested
    val signatureDeadline: Date? = null,
    val validFrom: Date? = null,
    val validUntil: Date? = null,
    val signedAt: Date? = null,

    // Sent back in UpdateLeaseAgreementRequest.version: a write based on a stale read is refused
    val version: Long = 0,

    // The listing mandate and the accepted Offer a Lease agreement is attached to; null for any other Contract
    val mandateId: Long? = null,
    val offerId: Long? = null,

    // The fields the listing Agent entered on a Lease agreement; null for any other Contract
    val leaseAgreement: LeaseAgreement? = null,
)

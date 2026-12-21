package com.wutsi.ndopify.contract.dto

import com.wutsi.ndopify.refdata.dto.Money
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
    @Deprecated("The visit fee lives on the mandate since #835; always empty until a later release removes it")
    val visitFee: Money = Money(), // Per visit, paid to the agent offline; 0 = none

    // The success commission, in % of the base the contract states: the final sale price, or the lease's total rent
    // over its signed duration (1..20, two decimals at most). Null on a legacy rental row
    val commissionRate: Double? = null,
    val signatureRequestedAt: Date? = null, // When the signature was last requested
    val signatureDeadline: Date? = null,
    val validFrom: Date? = null,
    val validUntil: Date? = null,
    val signedAt: Date? = null,
)

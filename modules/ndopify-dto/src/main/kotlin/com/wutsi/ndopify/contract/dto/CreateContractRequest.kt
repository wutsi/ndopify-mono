package com.wutsi.ndopify.contract.dto

import com.wutsi.ndopify.refdata.dto.Money
import jakarta.validation.Valid
import jakarta.validation.constraints.NotEmpty

data class CreateContractRequest(
    val type: ContractType = ContractType.UNKNOWN,

    @get:NotEmpty @get:Valid val parties: List<CreateContractParty> = emptyList(),

    // How long the contract is valid, from its signature by the last party
    val durationMonths: Int = 0,

    /** @deprecated Ignored since #835: the visit fee lives on the mandate; kept on the wire until a later release. */
    @Deprecated("Ignored since #835: the visit fee lives on the mandate; removed in a later release")
    val visitFee: Money? = null,

    // A mandate contract's commission in % of its base (1..20, two decimals at most); ignored by a LEASE_AGREEMENT
    val commissionRate: Double? = null,
)

data class CreateContractParty(
    val partyId: Long = -1,
    @get:NotEmpty val legalName: String = "",
    @get:NotEmpty val legalEmail: String = "",
    val role: ContractPartyRole = ContractPartyRole.UNKNOWN,

    // False for a party named in the contract that doesn't sign it: it's not asked to, and can't
    val signatureRequired: Boolean = true,
)

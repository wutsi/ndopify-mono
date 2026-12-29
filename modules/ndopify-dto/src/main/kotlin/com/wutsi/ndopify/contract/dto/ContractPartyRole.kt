package com.wutsi.ndopify.contract.dto

enum class ContractPartyRole {
    UNKNOWN,
    MANDATOR,
    AGENT,
    GUARANTOR,

    /** The Owner of a Lease agreement: signs it. */
    OWNER,

    /** The Renter of a Lease agreement: signs it. */
    RENTER,
}

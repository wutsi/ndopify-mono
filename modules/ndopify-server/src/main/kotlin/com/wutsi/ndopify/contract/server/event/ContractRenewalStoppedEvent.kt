package com.wutsi.ndopify.contract.server.event

/**
 * Published by `ContractService.stopRenewal`, inside its transaction, once the next renewal is stopped:
 * [stoppedByContractPartyId] is the signing contract party that stopped it, null when the mandate's agent did.
 */
data class ContractRenewalStoppedEvent(
    val contractId: String,
    val tenantId: Long,
    val stoppedByContractPartyId: String? = null,
)

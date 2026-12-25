package com.wutsi.ndopify.contract.server.event

import java.util.Date

/**
 * Published by `ContractService.renew`, inside its transaction, once per renewal of a contract: the renewal anchored on
 * [renewedAt] (the previous end date) and it reached [validUntil]. Carries ids and dates rather than the entity, so
 * listeners reload what they need.
 */
data class ContractRenewedEvent(
    val contractId: String,
    val tenantId: Long,
    val renewedAt: Date,
    val validUntil: Date,
)

package com.wutsi.ndopify.contract.server.event

import java.util.Date

/**
 * Published by `ContractService.remind`, inside its transaction, once the reminder for [validUntil] (the contract's
 * current end date) is due and marked sent: listeners reload the contract and e-mail its customer and the agent.
 */
data class ContractRenewalReminderEvent(
    val contractId: String,
    val tenantId: Long,
    val validUntil: Date,
)

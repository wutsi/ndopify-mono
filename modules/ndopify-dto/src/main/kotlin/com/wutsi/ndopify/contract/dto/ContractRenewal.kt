package com.wutsi.ndopify.contract.dto

import java.util.Date

/**
 * One past renewal of a contract (PRD-007): [renewedAt] is the previous end date the renewal anchored on, and
 * [validUntil] the new end date it reached.
 */
data class ContractRenewal(
    val renewedAt: Date = Date(),
    val validUntil: Date = Date(),
)

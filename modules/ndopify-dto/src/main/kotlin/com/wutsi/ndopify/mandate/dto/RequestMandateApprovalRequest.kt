package com.wutsi.ndopify.mandate.dto

import com.wutsi.ndopify.refdata.dto.Money

/**
 * The terms the agent confirms when sending a mandate's contract — its duration, the mandate's per-visit fee (written
 * to the mandate, not the contract), the contract's auto-renewal option and its commission in % of the base the
 * mandate states (the sale price, or the signed lease's total rent). A null value keeps the contract's current ones
 * (or the tenant default for a new one; auto-renewal off for a new contract) and leaves the mandate's fee as it is.
 */
data class RequestMandateApprovalRequest(
    val durationMonths: Int? = null,
    val visitFee: Money? = null,
    val commissionRate: Double? = null,
    val autoRenewal: Boolean? = null,
)

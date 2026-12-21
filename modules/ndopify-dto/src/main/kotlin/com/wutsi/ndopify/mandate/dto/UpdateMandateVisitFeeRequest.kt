package com.wutsi.ndopify.mandate.dto

import com.wutsi.ndopify.refdata.dto.Money

/**
 * A mandate's new per-visit fee: a whole amount >= 0 in the tenant's currency (0 = no fee), paid to the agent at each
 * visit. [version] is the mandate's, for the optimistic-lock 409.
 */
data class UpdateMandateVisitFeeRequest(
    val visitFee: Money = Money(),
    val version: Long? = null,
)

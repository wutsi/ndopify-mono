package com.wutsi.ndopify.npc.ui.findproperty

import com.wutsi.ndopify.listing.dto.MovingPeriod
import com.wutsi.ndopify.mandate.dto.FinancingType

/**
 * Step "budget". The amount is text: it may come with thousands separators ("150 000"). The lease term is text too, so
 * a hand-edited value outside the select's months gets the step's error instead of a binding failure.
 */
data class BudgetForm(
    val priceAmount: String? = null,
    val movingPeriod: MovingPeriod? = null,
    val financingType: FinancingType? = null,
    val leaseTerm: String? = null,
)

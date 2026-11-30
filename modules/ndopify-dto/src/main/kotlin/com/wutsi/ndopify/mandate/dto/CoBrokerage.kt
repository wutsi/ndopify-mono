package com.wutsi.ndopify.mandate.dto

import com.wutsi.ndopify.refdata.dto.Money

/**
 * A mandate's co-brokerage offer: the share of the mandate agent's own commission a co-broking agent earns, and the
 * estimate computed on the mandate's figures. [amount] and [base] are null together when a figure is missing (no
 * contract yet, no price, or a rental without a lease term); a computed zero is a [Money] with amount 0.
 */
data class CoBrokerage(
    val rate: Int = 50,
    val amount: Money? = null,
    val base: Money? = null,
)

package com.wutsi.ndopify.mandate.dto

/** A mandate's new co-brokerage share, 0..50; [version] is the mandate's, for the optimistic-lock 409. */
data class UpdateMandateCoBrokerageRequest(
    val rate: Int = 50,
    val version: Long? = null,
)

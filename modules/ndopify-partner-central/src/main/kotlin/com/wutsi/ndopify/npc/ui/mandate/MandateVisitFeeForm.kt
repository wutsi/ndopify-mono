package com.wutsi.ndopify.npc.ui.mandate

/**
 * The visit-fee page's one answer and the mandate's version the page was opened on; Strings/Long? on purpose, so a
 * hand-edited value is a field error, and the version is the one the page posted (a stale one answers 409).
 */
data class MandateVisitFeeForm(
    val visitFee: String = "",
    val version: Long? = null,
)

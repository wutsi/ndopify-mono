package com.wutsi.ndopify.npc.ui.mandate

/** The terms the agent confirms when sending a mandate's contract: its duration and its commission. */
data class MandateContractForm(
    val durationMonths: String = "",
    val commissionRate: String = "", // Strings, so a hand-edited value is a field error, not a 400
)

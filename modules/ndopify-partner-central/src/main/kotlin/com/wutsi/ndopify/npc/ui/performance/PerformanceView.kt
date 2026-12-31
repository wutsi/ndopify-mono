package com.wutsi.ndopify.npc.ui.performance

import com.wutsi.ndopify.agent.dto.AgentStatsPeriod
import com.wutsi.ndopify.listing.dto.ListingType

/** One period anchor of *Ma performance*: its French label, its URL and whether it is the selected period. */
data class PerformancePeriodLinkView(
    val label: String,
    val href: String,
    val current: Boolean,
)

/** One rate row: its label, its definition, the formatted percentage and its `n sur m` count. */
data class PerformanceRateView(
    val label: String,
    val definition: String,
    val value: String,
    val count: String,
)

/**
 * One formatted count row of a transaction type. [total] marks the key money rows — the closed-deals total after
 * `Clôturés` and the commissions total after it; it is false for the count rows.
 */
data class PerformanceCountView(
    val label: String,
    val value: String,
    val total: Boolean = false,
)

/** One transaction type card: Location or Vente, its activity and (when active) its rates and counts. */
data class PerformanceTypeView(
    val listingType: ListingType,
    val label: String,
    val active: Boolean,
    val rates: List<PerformanceRateView>,
    val counts: List<PerformanceCountView>,
)

/**
 * The *Ma performance* page's model. When [unavailable] is true the page renders only the unavailable state with
 * [retryUrl] (no periods nor cards). Otherwise [periods] are the two period anchors, [types] are Location then Vente,
 * and [emptyPeriod] is true when neither type is active.
 */
data class PerformanceView(
    val period: AgentStatsPeriod,
    val periods: List<PerformancePeriodLinkView>,
    val types: List<PerformanceTypeView>,
    val emptyPeriod: Boolean,
    val unavailable: Boolean,
    val retryUrl: String,
)

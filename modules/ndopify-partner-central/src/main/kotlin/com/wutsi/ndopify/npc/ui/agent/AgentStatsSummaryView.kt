package com.wutsi.ndopify.npc.ui.agent

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.npc.ui.performance.PerformancePeriodLinkView

/** One compact rate row of the profile's *Performance* section: its label and formatted value. */
data class AgentStatsRateView(
    val label: String,
    val value: String,
)

/** One compact count row of the profile's *Performance* section: its label and formatted value. */
data class AgentStatsCountView(
    val label: String,
    val value: String,
)

/**
 * One transaction type card of the profile's *Performance* section: Location or Vente, whether it has activity in
 * the selected period, and its three rates and two counts when active (empty lists when inactive).
 */
data class AgentStatsTypeView(
    val listingType: ListingType,
    val label: String,
    val active: Boolean,
    val rates: List<AgentStatsRateView>,
    val counts: List<AgentStatsCountView>,
)

/**
 * The compact *Performance* section on the agent profile. [heading] is *Ma performance* for the signed-in agent's
 * own profile and *Performance* for a peer. When [unavailable] is true the section renders only the warning (no
 * periods nor cards). Otherwise [periods] are the two period anchors, [types] are Location then Vente, and
 * [emptyPeriod] is true when neither type is active.
 */
data class AgentStatsSummaryView(
    val heading: String,
    val unavailable: Boolean,
    val periods: List<PerformancePeriodLinkView>,
    val types: List<AgentStatsTypeView>,
    val emptyPeriod: Boolean,
)

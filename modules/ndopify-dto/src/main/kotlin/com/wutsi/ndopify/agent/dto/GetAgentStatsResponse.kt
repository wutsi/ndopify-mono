package com.wutsi.ndopify.agent.dto

/**
 * An agent's stats per transaction type for one period: Location (RENTAL) first, Vente (SALE) second, both
 * always present with zeros for a type with no activity.
 */
data class GetAgentStatsResponse(
    val period: AgentStatsPeriod = AgentStatsPeriod.UNKNOWN,
    val performances: List<AgentStats> = emptyList(),
)

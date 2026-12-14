package com.wutsi.ndopify.agent.dto

/**
 * An agent's performance per transaction type for one period: Location (RENTAL) first, Vente (SALE) second, both
 * always present with zeros for a type with no activity.
 */
data class GetAgentPerformanceResponse(
    val period: AgentPerformancePeriod = AgentPerformancePeriod.UNKNOWN,
    val performances: List<AgentPerformance> = emptyList(),
)

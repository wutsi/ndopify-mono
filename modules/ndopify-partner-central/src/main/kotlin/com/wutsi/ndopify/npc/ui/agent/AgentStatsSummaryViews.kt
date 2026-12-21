package com.wutsi.ndopify.npc.ui.agent

import com.wutsi.ndopify.agent.dto.AgentStats
import com.wutsi.ndopify.agent.dto.AgentStatsPeriod
import com.wutsi.ndopify.npc.ui.performance.PerformanceCopy
import com.wutsi.ndopify.npc.ui.performance.PerformancePeriodLinkView
import com.wutsi.ndopify.npc.ui.performance.PerformanceRules
import com.wutsi.ndopify.web.core.service.TenantFormatter

/**
 * Builds the compact *Performance* section of the agent profile from the server's raw counts, reusing
 * [PerformanceRules] and the shared [PerformanceCopy] labels.
 *
 * `null` performances mean the performance read failed: the unavailable view, with no period links nor cards.
 * Otherwise [AgentProfileRules.periodUrl] keeps the viewed agent's id, page (above 1) and valid back link in both
 * period anchors.
 */
object AgentStatsSummaryViews {
    fun of(
        agentId: Long,
        page: Int,
        back: String?,
        period: AgentStatsPeriod,
        performances: List<AgentStats>?,
        formatter: TenantFormatter,
    ): AgentStatsSummaryView {
        if (performances == null) {
            return AgentStatsSummaryView(
                unavailable = true,
                periods = emptyList(),
                types = emptyList(),
                emptyPeriod = false,
            )
        }

        val types = PerformanceRules.byType(performances).map { typeView(it, formatter) }
        return AgentStatsSummaryView(
            unavailable = false,
            periods = listOf(
                PerformancePeriodLinkView(
                    label = PerformanceCopy.PERIOD_12_MONTHS,
                    href = AgentProfileRules.periodUrl(agentId, AgentStatsPeriod.LAST_12_MONTHS, page, back),
                    current = period != AgentStatsPeriod.ALL_TIME,
                ),
                PerformancePeriodLinkView(
                    label = PerformanceCopy.PERIOD_ALL_TIME,
                    href = AgentProfileRules.periodUrl(agentId, AgentStatsPeriod.ALL_TIME, page, back),
                    current = period == AgentStatsPeriod.ALL_TIME,
                ),
            ),
            types = types,
            emptyPeriod = types.none { it.active },
        )
    }

    private fun typeView(performance: AgentStats, formatter: TenantFormatter): AgentStatsTypeView {
        val active = PerformanceRules.active(performance)
        return AgentStatsTypeView(
            listingType = performance.listingType,
            label = PerformanceCopy.listingTypeLabel(performance.listingType),
            active = active,
            rates = if (active) rates(performance, formatter) else emptyList(),
            counts = if (active) counts(performance, formatter) else emptyList(),
        )
    }

    private fun rates(performance: AgentStats, formatter: TenantFormatter) = listOf(
        AgentStatsRateView(
            label = PerformanceCopy.RATE_ACCEPTANCE,
            value = PerformanceRules.rate(
                PerformanceRules.accepted(performance),
                PerformanceRules.answered(performance),
                formatter,
            ),
        ),
        AgentStatsRateView(
            label = PerformanceCopy.RATE_CONVERSION,
            value = PerformanceRules.rate(performance.closedMandates, performance.mandatesTakenOn, formatter),
        ),
        AgentStatsRateView(
            label = PerformanceCopy.RATE_VISIT,
            value = PerformanceRules.rate(performance.completedVisits, performance.assignedVisits, formatter),
        ),
    )

    private fun counts(performance: AgentStats, formatter: TenantFormatter) = listOf(
        AgentStatsCountView(
            label = PerformanceCopy.CLOSED_MANDATES,
            value = formatter.count(performance.closedMandates.toLong()),
        ),
        AgentStatsCountView(
            label = PerformanceCopy.COMPLETED_VISITS,
            value = formatter.count(performance.completedVisits.toLong()),
        ),
    )
}

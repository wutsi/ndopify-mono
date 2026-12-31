package com.wutsi.ndopify.npc.ui.performance

import com.wutsi.ndopify.agent.dto.AgentStats
import com.wutsi.ndopify.agent.dto.AgentStatsPeriod
import com.wutsi.ndopify.web.core.service.TenantFormatter

/**
 * Builds *Ma performance*'s model from the server's raw counts. Location (`RENTAL`) always comes first, Vente
 * (`SALE`) second, each filled with zeros when the response omits it. `null` performances mean the read failed: the
 * unavailable view, with the retry URL of the selected [AgentStatsPeriod] and no period links nor cards.
 *
 * Every French label and definition comes from [PerformanceCopy]; the template only renders the model.
 *
 * An active type's counts include the closed-deals total after `Clôturés` and the commissions total right after it,
 * each only when its field on [AgentStats] is non-null: `null` means an older server omitted the field (or the caller
 * may not read the agent's earnings), so the row is omitted instead of showing a false zero. A non-null `0` renders
 * the formatted zero total.
 */
object PerformanceViews {
    fun of(
        performances: List<AgentStats>?,
        period: AgentStatsPeriod,
        formatter: TenantFormatter,
    ): PerformanceView {
        val retryUrl = PerformanceRules.url(period)
        if (performances == null) {
            return PerformanceView(
                period = period,
                periods = emptyList(),
                types = emptyList(),
                emptyPeriod = false,
                unavailable = true,
                retryUrl = retryUrl,
            )
        }

        val types = PerformanceRules.byType(performances).map { typeView(it, formatter) }
        return PerformanceView(
            period = period,
            periods = periods(period),
            types = types,
            emptyPeriod = types.none { it.active },
            unavailable = false,
            retryUrl = retryUrl,
        )
    }

    private fun periods(period: AgentStatsPeriod) = listOf(
        PerformancePeriodLinkView(
            label = PerformanceCopy.PERIOD_12_MONTHS,
            href = PerformanceRules.url(AgentStatsPeriod.LAST_12_MONTHS),
            current = period != AgentStatsPeriod.ALL_TIME,
        ),
        PerformancePeriodLinkView(
            label = PerformanceCopy.PERIOD_ALL_TIME,
            href = PerformanceRules.url(AgentStatsPeriod.ALL_TIME),
            current = period == AgentStatsPeriod.ALL_TIME,
        ),
    )

    private fun typeView(performance: AgentStats, formatter: TenantFormatter): PerformanceTypeView {
        val active = PerformanceRules.active(performance)
        return PerformanceTypeView(
            listingType = performance.listingType,
            label = PerformanceCopy.listingTypeLabel(performance.listingType),
            active = active,
            rates = if (active) rates(performance, formatter) else emptyList(),
            counts = if (active) counts(performance, formatter) else emptyList(),
        )
    }

    private fun rates(performance: AgentStats, formatter: TenantFormatter) = listOf(
        rate(
            PerformanceCopy.RATE_ACCEPTANCE,
            PerformanceCopy.DEFINITION_ACCEPTANCE,
            performance.acceptedAssignments,
            performance.answeredAssignments,
            formatter,
        ),
        rate(
            PerformanceCopy.RATE_CONVERSION,
            PerformanceCopy.DEFINITION_CONVERSION,
            performance.closedMandates,
            performance.mandatesTakenOn,
            formatter,
        ),
        rate(
            PerformanceCopy.RATE_CANCELLATION,
            PerformanceCopy.DEFINITION_CANCELLATION,
            performance.cancelledMandates,
            performance.mandatesTakenOn,
            formatter,
        ),
        rate(
            PerformanceCopy.RATE_VISIT,
            PerformanceCopy.DEFINITION_VISIT,
            performance.completedVisits,
            performance.assignedVisits,
            formatter,
        ),
    )

    private fun rate(
        label: String,
        definition: String,
        numerator: Int,
        denominator: Int,
        formatter: TenantFormatter,
    ) = PerformanceRateView(
        label = label,
        definition = definition,
        value = PerformanceRules.rate(numerator, denominator, formatter),
        count = PerformanceRules.fraction(numerator, denominator, formatter),
    )

    private fun counts(performance: AgentStats, formatter: TenantFormatter): List<PerformanceCountView> {
        val counts = mutableListOf(
            PerformanceCountView(
                PerformanceCopy.MANDATES_TAKEN_ON,
                formatter.count(performance.mandatesTakenOn.toLong()),
            ),
            PerformanceCountView(PerformanceCopy.IN_PROGRESS, formatter.count(performance.inProgressMandates.toLong())),
            PerformanceCountView(PerformanceCopy.CANCELLED, formatter.count(performance.cancelledMandates.toLong())),
            PerformanceCountView(PerformanceCopy.CLOSED, formatter.count(performance.closedMandates.toLong())),
        )
        val total = PerformanceRules.money(performance.closedDealsValue, formatter)
        if (total != null) {
            counts += PerformanceCountView(
                label = PerformanceCopy.totalLabel(performance.listingType),
                value = total,
                total = true,
            )
        }
        val commissions = PerformanceRules.money(performance.earnedCommissions, formatter)
        if (commissions != null) {
            counts += PerformanceCountView(
                label = PerformanceCopy.COMMISSIONS,
                value = commissions,
                total = true,
            )
        }
        counts += PerformanceCountView(
            PerformanceCopy.COMPLETED_VISITS,
            formatter.count(performance.completedVisits.toLong()),
        )
        return counts
    }
}

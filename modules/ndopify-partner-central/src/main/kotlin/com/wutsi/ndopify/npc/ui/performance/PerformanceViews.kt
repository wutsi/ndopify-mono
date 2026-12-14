package com.wutsi.ndopify.npc.ui.performance

import com.wutsi.ndopify.agent.dto.AgentPerformance
import com.wutsi.ndopify.agent.dto.AgentPerformancePeriod
import com.wutsi.ndopify.web.core.service.TenantFormatter

/**
 * Builds *Ma performance*'s model from the server's raw counts. Location (`RENTAL`) always comes first, Vente
 * (`SALE`) second, each filled with zeros when the response omits it. `null` performances mean the read failed: the
 * unavailable view, with the retry URL of the selected [AgentPerformancePeriod] and no period links nor cards.
 *
 * Every French label and definition comes from [PerformanceCopy]; the template only renders the model.
 */
object PerformanceViews {
    fun of(
        performances: List<AgentPerformance>?,
        period: AgentPerformancePeriod,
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

    private fun periods(period: AgentPerformancePeriod) = listOf(
        PerformancePeriodLinkView(
            label = PerformanceCopy.PERIOD_12_MONTHS,
            href = PerformanceRules.url(AgentPerformancePeriod.LAST_12_MONTHS),
            current = period != AgentPerformancePeriod.ALL_TIME,
        ),
        PerformancePeriodLinkView(
            label = PerformanceCopy.PERIOD_ALL_TIME,
            href = PerformanceRules.url(AgentPerformancePeriod.ALL_TIME),
            current = period == AgentPerformancePeriod.ALL_TIME,
        ),
    )

    private fun typeView(performance: AgentPerformance, formatter: TenantFormatter): PerformanceTypeView {
        val active = PerformanceRules.active(performance)
        return PerformanceTypeView(
            listingType = performance.listingType,
            label = PerformanceCopy.listingTypeLabel(performance.listingType),
            active = active,
            rates = if (active) rates(performance, formatter) else emptyList(),
            counts = if (active) counts(performance, formatter) else emptyList(),
        )
    }

    private fun rates(performance: AgentPerformance, formatter: TenantFormatter) = listOf(
        rate(
            PerformanceCopy.RATE_ACCEPTANCE,
            PerformanceCopy.DEFINITION_ACCEPTANCE,
            performance.acceptedOffers,
            performance.answeredOffers,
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

    private fun counts(performance: AgentPerformance, formatter: TenantFormatter) = listOf(
        PerformanceCountView(PerformanceCopy.MANDATES_TAKEN_ON, formatter.count(performance.mandatesTakenOn.toLong())),
        PerformanceCountView(PerformanceCopy.IN_PROGRESS, formatter.count(performance.inProgressMandates.toLong())),
        PerformanceCountView(PerformanceCopy.CANCELLED, formatter.count(performance.cancelledMandates.toLong())),
        PerformanceCountView(PerformanceCopy.CLOSED, formatter.count(performance.closedMandates.toLong())),
        PerformanceCountView(PerformanceCopy.COMPLETED_VISITS, formatter.count(performance.completedVisits.toLong())),
    )
}

package com.wutsi.ndopify.npc.ui.performance

import com.wutsi.ndopify.agent.dto.AgentPerformance
import com.wutsi.ndopify.agent.dto.AgentPerformancePeriod
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.web.core.service.TenantFormatter

/**
 * Builds *Ma performance*'s model from the server's raw counts. Location (`RENTAL`) always comes first, Vente
 * (`SALE`) second, each filled with zeros when the response omits it. `null` performances mean the read failed: the
 * unavailable view, with the retry URL of the selected [AgentPerformancePeriod] and no period links nor cards.
 *
 * Every French label and definition lives here; the template only renders the model.
 */
object PerformanceViews {
    private val TYPES = listOf(ListingType.RENTAL, ListingType.SALE)
    private val TYPE_LABELS = mapOf(
        ListingType.RENTAL to "Location",
        ListingType.SALE to "Vente",
    )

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

        val types = TYPES.map { type ->
            val performance = performances.firstOrNull { it.listingType == type }
                ?: AgentPerformance(listingType = type)
            typeView(performance, formatter)
        }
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
            label = "12 derniers mois",
            href = PerformanceRules.url(AgentPerformancePeriod.LAST_12_MONTHS),
            current = period != AgentPerformancePeriod.ALL_TIME,
        ),
        PerformancePeriodLinkView(
            label = "Tout le temps",
            href = PerformanceRules.url(AgentPerformancePeriod.ALL_TIME),
            current = period == AgentPerformancePeriod.ALL_TIME,
        ),
    )

    private fun typeView(performance: AgentPerformance, formatter: TenantFormatter): PerformanceTypeView {
        val active = PerformanceRules.active(performance)
        return PerformanceTypeView(
            listingType = performance.listingType,
            label = TYPE_LABELS.getValue(performance.listingType),
            active = active,
            rates = if (active) rates(performance, formatter) else emptyList(),
            counts = if (active) counts(performance, formatter) else emptyList(),
        )
    }

    private fun rates(performance: AgentPerformance, formatter: TenantFormatter) = listOf(
        rate(
            "Taux d'acceptation",
            "Acceptées sur offres répondues",
            performance.acceptedOffers,
            performance.answeredOffers,
            formatter,
        ),
        rate(
            "Taux de conversion",
            "Clôturés sur mandats pris en charge",
            performance.closedMandates,
            performance.mandatesTakenOn,
            formatter,
        ),
        rate(
            "Taux d'annulation",
            "Annulés sur mandats pris en charge",
            performance.cancelledMandates,
            performance.mandatesTakenOn,
            formatter,
        ),
        rate(
            "Taux de visite réalisée",
            "Visites réalisées sur visites attribuées",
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
        PerformanceCountView("Mandats pris en charge", formatter.count(performance.mandatesTakenOn.toLong())),
        PerformanceCountView("En cours", formatter.count(performance.inProgressMandates.toLong())),
        PerformanceCountView("Annulés", formatter.count(performance.cancelledMandates.toLong())),
        PerformanceCountView("Clôturés", formatter.count(performance.closedMandates.toLong())),
        PerformanceCountView("Visites réalisées", formatter.count(performance.completedVisits.toLong())),
    )
}

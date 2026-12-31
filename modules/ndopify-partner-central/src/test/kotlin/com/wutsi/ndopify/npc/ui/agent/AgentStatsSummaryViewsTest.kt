package com.wutsi.ndopify.npc.ui.agent

import com.wutsi.ndopify.agent.dto.AgentStats
import com.wutsi.ndopify.agent.dto.AgentStatsPeriod
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.npc.service.TenantFixtures
import com.wutsi.ndopify.npc.ui.agent.AgentProfileFixtures.PERFORMANCES
import com.wutsi.ndopify.npc.ui.agent.AgentProfileFixtures.PERFORMANCES_ALL_TIME
import com.wutsi.ndopify.npc.ui.agent.AgentProfileFixtures.RENTAL_12M
import com.wutsi.ndopify.npc.ui.agent.AgentProfileFixtures.SALE_12M
import com.wutsi.ndopify.npc.ui.agent.AgentProfileFixtures.ZERO_RENTAL
import com.wutsi.ndopify.npc.ui.agent.AgentProfileFixtures.ZERO_SALE
import com.wutsi.ndopify.npc.ui.performance.PerformanceCopy
import com.wutsi.ndopify.npc.ui.performance.PerformancePeriodLinkView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AgentStatsSummaryViewsTest {
    private val formatter = TenantFixtures.FORMATTER

    private fun summary(
        period: AgentStatsPeriod = AgentStatsPeriod.LAST_12_MONTHS,
        performances: List<AgentStats>? = PERFORMANCES,
        page: Int = 1,
        back: String? = null,
    ) = AgentStatsSummaryViews.of(30, page, back, period, performances, formatter)

    @Test
    fun `AC3 - the summary carries the period links for the default and all-time periods`() {
        val peer = summary()

        assertEquals(
            listOf(
                PerformancePeriodLinkView("12 derniers mois", "/agent?id=30", true),
                PerformancePeriodLinkView("Tout le temps", "/agent?id=30&period=all", false),
            ),
            peer.periods,
        )

        val allTime = summary(period = AgentStatsPeriod.ALL_TIME, page = 2, back = "/listings/501")
        assertEquals(
            listOf(
                PerformancePeriodLinkView("12 derniers mois", "/agent?id=30&page=2&back=/listings/501", false),
                PerformancePeriodLinkView(
                    "Tout le temps",
                    "/agent?id=30&page=2&back=/listings/501&period=all",
                    true,
                ),
            ),
            allTime.periods,
        )
    }

    @Test
    fun `AC2 - the profile Performance section shows the acceptance rate from the assignment fields, an inactive type included`() {
        val view = summary(performances = listOf(RENTAL_12M, ZERO_SALE))

        assertTrue(view.types[0].active)
        assertEquals(
            listOf(
                AgentStatsRateView("Taux d'acceptation", "85\u00A0%"),
                AgentStatsRateView("Taux de conversion", "73\u00A0%"),
                AgentStatsRateView("Taux de visite réalisée", "82\u00A0%"),
            ),
            view.types[0].rates,
        )
        assertFalse(view.types[1].active)
        assertEquals(emptyList(), view.types[1].rates)
        assertEquals(emptyList(), view.types[1].counts)
    }

    @Test
    fun `AC5 - the compact Performance section shows no total value`() {
        val view = summary(
            performances = listOf(
                RENTAL_12M.copy(closedDealsValue = 18_000_000L),
                SALE_12M.copy(closedDealsValue = 125_000_000L),
            ),
        )

        assertEquals(
            listOf(
                AgentStatsCountView("Mandats clôturés", "8"),
                AgentStatsCountView("Visites réalisées", "18"),
            ),
            view.types[0].counts,
        )
        assertEquals(
            listOf(
                AgentStatsCountView("Mandats clôturés", "2"),
                AgentStatsCountView("Visites réalisées", "5"),
            ),
            view.types[1].counts,
        )
        assertTrue(view.types.flatMap { it.counts }.none { it.label.startsWith("Total des") })
    }

    @Test
    fun `AC6 - the compact Performance section never shows commissions`() {
        val view = summary(
            performances = listOf(
                RENTAL_12M.copy(earnedCommissions = 640_000L),
                SALE_12M.copy(earnedCommissions = 36_500_000L),
            ),
        )

        assertEquals(
            listOf(
                AgentStatsCountView("Mandats clôturés", "8"),
                AgentStatsCountView("Visites réalisées", "18"),
            ),
            view.types[0].counts,
        )
        assertTrue(view.types.flatMap { it.counts }.none { it.label == PerformanceCopy.COMMISSIONS })
    }

    @Test
    fun `AC2 - active Location and Vente cards show the three rates and two counts in order with tenant formatting`() {
        val view = summary()

        assertFalse(view.unavailable)
        assertFalse(view.emptyPeriod)
        assertEquals(listOf("Location", "Vente"), view.types.map { it.label })
        assertEquals(listOf(ListingType.RENTAL, ListingType.SALE), view.types.map { it.listingType })
        assertTrue(view.types.all { it.active })

        val rental = view.types[0]
        assertEquals(
            listOf(
                AgentStatsRateView("Taux d'acceptation", "85\u00A0%"),
                AgentStatsRateView("Taux de conversion", "73\u00A0%"),
                AgentStatsRateView("Taux de visite réalisée", "82\u00A0%"),
            ),
            rental.rates,
        )
        assertEquals(
            listOf(
                AgentStatsCountView("Mandats clôturés", "8"),
                AgentStatsCountView("Visites réalisées", "18"),
            ),
            rental.counts,
        )

        val sale = view.types[1]
        assertEquals(
            listOf(
                AgentStatsRateView("Taux d'acceptation", "80\u00A0%"),
                AgentStatsRateView("Taux de conversion", "50\u00A0%"),
                AgentStatsRateView("Taux de visite réalisée", "63\u00A0%"),
            ),
            sale.rates,
        )
        assertEquals(
            listOf(
                AgentStatsCountView("Mandats clôturés", "2"),
                AgentStatsCountView("Visites réalisées", "5"),
            ),
            sale.counts,
        )
    }

    @Test
    fun `AC2 - a rate with a zero denominator shows an em dash`() {
        val visitsMissing = AgentStats(
            listingType = ListingType.RENTAL,
            answeredAssignments = 1,
            acceptedAssignments = 1,
            mandatesTakenOn = 1,
            closedMandates = 1,
            assignedVisits = 0,
            completedVisits = 0,
        )

        val rental = summary(performances = listOf(visitsMissing, SALE_12M)).types[0]

        assertTrue(rental.active)
        assertEquals("100\u00A0%", rental.rates[0].value)
        assertEquals("100\u00A0%", rental.rates[1].value)
        assertEquals("—", rental.rates[2].value)
    }

    @Test
    fun `AC3 - both types are returned Location then Vente and a missing row is zero-filled`() {
        val view = summary(performances = listOf(AgentStats(listingType = ListingType.UNKNOWN), SALE_12M, RENTAL_12M))

        assertEquals(listOf(ListingType.RENTAL, ListingType.SALE), view.types.map { it.listingType })
        assertTrue(view.types.all { it.active })
        assertFalse(view.emptyPeriod)

        val missingRental = summary(performances = listOf(SALE_12M))
        assertEquals(listOf("Location", "Vente"), missingRental.types.map { it.label })
        assertFalse(missingRental.types[0].active)
        assertEquals(emptyList(), missingRental.types[0].rates)
        assertEquals(emptyList(), missingRental.types[0].counts)
        assertTrue(missingRental.types[1].active)
        assertFalse(missingRental.emptyPeriod)
    }

    @Test
    fun `all time period links mark Tout le temps current`() {
        val view = summary(period = AgentStatsPeriod.ALL_TIME, performances = PERFORMANCES_ALL_TIME)

        assertEquals(
            listOf(
                PerformancePeriodLinkView("12 derniers mois", "/agent?id=30", false),
                PerformancePeriodLinkView("Tout le temps", "/agent?id=30&period=all", true),
            ),
            view.periods,
        )
        assertEquals("87\u00A0%", view.types[0].rates[0].value)
        assertEquals("60\u00A0%", view.types[0].rates[1].value)
        assertEquals("80\u00A0%", view.types[0].rates[2].value)
        assertEquals(listOf("12", "24"), view.types[0].counts.map { it.value })
        assertEquals(listOf("80\u00A0%", "50\u00A0%", "75\u00A0%"), view.types[1].rates.map { it.value })
        assertEquals(listOf("4", "9"), view.types[1].counts.map { it.value })
    }

    @Test
    fun `AC4 - an inactive type has no rates or counts and both inactive marks the period empty`() {
        val partial = summary(performances = listOf(RENTAL_12M, ZERO_SALE))

        assertFalse(partial.emptyPeriod)
        assertTrue(partial.types[0].active)
        assertFalse(partial.types[1].active)
        assertEquals(emptyList(), partial.types[1].rates)
        assertEquals(emptyList(), partial.types[1].counts)

        val empty = summary(performances = listOf(ZERO_RENTAL, ZERO_SALE))
        assertTrue(empty.emptyPeriod)
        assertEquals(listOf("Location", "Vente"), empty.types.map { it.label })
        assertTrue(empty.types.none { it.active })
        assertEquals(
            listOf(
                PerformancePeriodLinkView("12 derniers mois", "/agent?id=30", true),
                PerformancePeriodLinkView("Tout le temps", "/agent?id=30&period=all", false),
            ),
            empty.periods,
        )
    }

    @Test
    fun `AC5 - null performances produce the unavailable view with no periods or cards`() {
        val view = summary(performances = null)

        assertTrue(view.unavailable)
        assertEquals(emptyList(), view.periods)
        assertEquals(emptyList(), view.types)
        assertFalse(view.emptyPeriod)
    }
}

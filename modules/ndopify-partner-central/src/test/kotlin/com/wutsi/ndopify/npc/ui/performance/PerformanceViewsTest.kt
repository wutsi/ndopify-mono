package com.wutsi.ndopify.npc.ui.performance

import com.wutsi.ndopify.agent.dto.AgentStatsPeriod
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.npc.service.TenantFixtures
import com.wutsi.ndopify.npc.ui.performance.PerformanceViewFixtures.RENTAL_12M
import com.wutsi.ndopify.npc.ui.performance.PerformanceViewFixtures.RENTAL_ALL_TIME
import com.wutsi.ndopify.npc.ui.performance.PerformanceViewFixtures.SALE_12M
import com.wutsi.ndopify.npc.ui.performance.PerformanceViewFixtures.SALE_ALL_TIME
import com.wutsi.ndopify.npc.ui.performance.PerformanceViewFixtures.VISITS_ONLY
import com.wutsi.ndopify.npc.ui.performance.PerformanceViewFixtures.ZERO_RENTAL
import com.wutsi.ndopify.npc.ui.performance.PerformanceViewFixtures.ZERO_SALE
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PerformanceViewsTest {
    private val formatter = TenantFixtures.FORMATTER

    @Test
    fun `AC5 - active Location and Vente cards carry the exact labels, definitions, rates and counts`() {
        val view = PerformanceViews.of(listOf(RENTAL_12M, SALE_12M), AgentStatsPeriod.LAST_12_MONTHS, formatter)

        assertEquals(AgentStatsPeriod.LAST_12_MONTHS, view.period)
        assertEquals(
            listOf(
                PerformancePeriodLinkView("12 derniers mois", "/performance", true),
                PerformancePeriodLinkView("Tout le temps", "/performance?period=all", false),
            ),
            view.periods,
        )
        assertFalse(view.emptyPeriod)
        assertFalse(view.unavailable)
        assertEquals("/performance", view.retryUrl)

        assertEquals(listOf("Location", "Vente"), view.types.map { it.label })
        assertEquals(listOf(ListingType.RENTAL, ListingType.SALE), view.types.map { it.listingType })
        assertTrue(view.types.all { it.active })

        val rental = view.types[0]
        assertEquals(
            listOf(
                PerformanceRateView("Taux d'acceptation", "Acceptées sur attributions répondues", "78\u00A0%", "7 sur 9"),
                PerformanceRateView("Taux de conversion", "Clôturés sur mandats pris en charge", "57\u00A0%", "4 sur 7"),
                PerformanceRateView("Taux d'annulation", "Annulés sur mandats pris en charge", "14\u00A0%", "1 sur 7"),
                PerformanceRateView("Taux de visite réalisée", "Visites réalisées sur visites attribuées", "73\u00A0%", "11 sur 15"),
            ),
            rental.rates,
        )
        assertEquals(
            listOf(
                PerformanceCountView("Mandats pris en charge", "7"),
                PerformanceCountView("En cours", "2"),
                PerformanceCountView("Annulés", "1"),
                PerformanceCountView("Clôturés", "4"),
                PerformanceCountView("Total des locations", "18M\u00A0FCFA", true),
                PerformanceCountView("Commissions", "640K\u00A0FCFA", true),
                PerformanceCountView("Visites réalisées", "11"),
            ),
            rental.counts,
        )

        val sale = view.types[1]
        assertEquals(
            listOf(
                PerformanceRateView("Taux d'acceptation", "Acceptées sur attributions répondues", "83\u00A0%", "5 sur 6"),
                PerformanceRateView("Taux de conversion", "Clôturés sur mandats pris en charge", "40\u00A0%", "2 sur 5"),
                PerformanceRateView("Taux d'annulation", "Annulés sur mandats pris en charge", "20\u00A0%", "1 sur 5"),
                PerformanceRateView("Taux de visite réalisée", "Visites réalisées sur visites attribuées", "67\u00A0%", "4 sur 6"),
            ),
            sale.rates,
        )
        assertEquals(
            listOf(
                PerformanceCountView("Mandats pris en charge", "5"),
                PerformanceCountView("En cours", "2"),
                PerformanceCountView("Annulés", "1"),
                PerformanceCountView("Clôturés", "2"),
                PerformanceCountView("Total des ventes", "125M\u00A0FCFA", true),
                PerformanceCountView("Commissions", "36,5M\u00A0FCFA", true),
                PerformanceCountView("Visites réalisées", "4"),
            ),
            sale.counts,
        )
    }

    @Test
    fun `AC3 - the acceptance definition reads the approved French copy`() {
        val view = PerformanceViews.of(listOf(RENTAL_12M, SALE_12M), AgentStatsPeriod.LAST_12_MONTHS, formatter)

        assertEquals(
            "Acceptées sur attributions répondues",
            view.types[0].rates.first { it.label == PerformanceCopy.RATE_ACCEPTANCE }.definition,
        )
        assertEquals(
            "Acceptées sur attributions répondues",
            view.types[1].rates.first { it.label == PerformanceCopy.RATE_ACCEPTANCE }.definition,
        )
    }

    @Test
    fun `AC2 - Ma performance shows the acceptance rate from the assignment fields, an inactive type included`() {
        val view = PerformanceViews.of(listOf(RENTAL_12M, ZERO_SALE), AgentStatsPeriod.LAST_12_MONTHS, formatter)

        assertEquals(
            PerformanceRateView("Taux d'acceptation", "Acceptées sur attributions répondues", "78\u00A0%", "7 sur 9"),
            view.types[0].rates[0],
        )
        assertEquals(
            listOf(
                PerformanceCountView("Mandats pris en charge", "7"),
                PerformanceCountView("En cours", "2"),
                PerformanceCountView("Annulés", "1"),
                PerformanceCountView("Clôturés", "4"),
                PerformanceCountView("Total des locations", "18M\u00A0FCFA", true),
                PerformanceCountView("Commissions", "640K\u00A0FCFA", true),
                PerformanceCountView("Visites réalisées", "11"),
            ),
            view.types[0].counts,
        )
        assertFalse(view.types[1].active)
        assertEquals(emptyList(), view.types[1].rates)
        assertEquals(emptyList(), view.types[1].counts)
    }

    @Test
    fun `AC1 - each active card carries the tenant-formatted total after Clôturés`() {
        val view = PerformanceViews.of(listOf(RENTAL_12M, SALE_12M), AgentStatsPeriod.LAST_12_MONTHS, formatter)

        val rental = view.types[0]
        assertEquals(
            PerformanceCountView("Total des locations", "18M\u00A0FCFA", true),
            rental.counts.single { it.label == PerformanceCopy.TOTAL_RENTAL },
        )
        assertTrue(
            rental.counts.indexOfFirst { it.label == PerformanceCopy.CLOSED } <
                rental.counts.indexOfFirst { it.label == PerformanceCopy.TOTAL_RENTAL },
        )
        assertTrue(
            rental.counts.indexOfFirst { it.label == PerformanceCopy.TOTAL_RENTAL } <
                rental.counts.indexOfFirst { it.label == PerformanceCopy.COMMISSIONS },
        )
        assertTrue(
            rental.counts.indexOfFirst { it.label == PerformanceCopy.COMMISSIONS } <
                rental.counts.indexOfFirst { it.label == PerformanceCopy.COMPLETED_VISITS },
        )

        val sale = view.types[1]
        assertEquals(
            PerformanceCountView("Total des ventes", "125M\u00A0FCFA", true),
            sale.counts.single { it.label == PerformanceCopy.TOTAL_SALE },
        )
        assertTrue(
            sale.counts.indexOfFirst { it.label == PerformanceCopy.CLOSED } <
                sale.counts.indexOfFirst { it.label == PerformanceCopy.TOTAL_SALE },
        )
        assertTrue(
            sale.counts.indexOfFirst { it.label == PerformanceCopy.TOTAL_SALE } <
                sale.counts.indexOfFirst { it.label == PerformanceCopy.COMMISSIONS },
        )
        assertTrue(
            sale.counts.indexOfFirst { it.label == PerformanceCopy.COMMISSIONS } <
                sale.counts.indexOfFirst { it.label == PerformanceCopy.COMPLETED_VISITS },
        )
    }

    @Test
    fun `AC1 - the commissions total sits after the closed-deals total before the visits`() {
        val view = PerformanceViews.of(listOf(RENTAL_12M, SALE_12M), AgentStatsPeriod.LAST_12_MONTHS, formatter)

        val rental = view.types[0]
        assertEquals(
            listOf(
                PerformanceCountView("Mandats pris en charge", "7"),
                PerformanceCountView("En cours", "2"),
                PerformanceCountView("Annulés", "1"),
                PerformanceCountView("Clôturés", "4"),
                PerformanceCountView("Total des locations", "18M\u00A0FCFA", true),
                PerformanceCountView("Commissions", "640K\u00A0FCFA", true),
                PerformanceCountView("Visites réalisées", "11"),
            ),
            rental.counts,
        )
        val sale = view.types[1]
        assertEquals(
            listOf("Mandats pris en charge", "En cours", "Annulés", "Clôturés", "Total des ventes", "Commissions", "Visites réalisées"),
            sale.counts.map { it.label },
        )
        assertEquals("36,5M\u00A0FCFA", sale.counts.single { it.label == PerformanceCopy.COMMISSIONS }.value)
        assertTrue(sale.counts.single { it.label == PerformanceCopy.COMMISSIONS }.total)
    }

    @Test
    fun `AC2 - the commissions total follows the selected period`() {
        val recent = PerformanceViews.of(listOf(RENTAL_12M, SALE_12M), AgentStatsPeriod.LAST_12_MONTHS, formatter)
        val all = PerformanceViews.of(listOf(RENTAL_ALL_TIME, SALE_ALL_TIME), AgentStatsPeriod.ALL_TIME, formatter)

        assertEquals(
            PerformanceCountView("Commissions", "640K\u00A0FCFA", true),
            recent.types[0].counts.single { it.label == PerformanceCopy.COMMISSIONS },
        )
        assertEquals(
            PerformanceCountView("Commissions", "1M\u00A0FCFA", true),
            all.types[0].counts.single { it.label == PerformanceCopy.COMMISSIONS },
        )
        assertEquals(
            PerformanceCountView("Commissions", "40M\u00A0FCFA", true),
            all.types[1].counts.single { it.label == PerformanceCopy.COMMISSIONS },
        )
    }

    @Test
    fun `AC3 - an active type with no recorded commission shows the zero total`() {
        val view = PerformanceViews.of(
            listOf(VISITS_ONLY, SALE_12M.copy(earnedCommissions = 0L)),
            AgentStatsPeriod.LAST_12_MONTHS,
            formatter,
        )

        assertEquals(
            PerformanceCountView("Commissions", "0\u00A0FCFA", true),
            view.types[0].counts.single { it.label == PerformanceCopy.COMMISSIONS },
        )
        assertEquals(
            PerformanceCountView("Commissions", "0\u00A0FCFA", true),
            view.types[1].counts.single { it.label == PerformanceCopy.COMMISSIONS },
        )
    }

    @Test
    fun `AC4 - an inactive type keeps no counts and an omitted earnedCommissions omits the commissions row`() {
        val inactive = PerformanceViews.of(listOf(RENTAL_12M, ZERO_SALE), AgentStatsPeriod.LAST_12_MONTHS, formatter)
        assertEquals(emptyList(), inactive.types[1].counts)
        assertTrue(inactive.types[1].counts.none { it.label == PerformanceCopy.COMMISSIONS })

        val older = PerformanceViews.of(
            listOf(RENTAL_12M.copy(earnedCommissions = null), SALE_12M.copy(earnedCommissions = null)),
            AgentStatsPeriod.LAST_12_MONTHS,
            formatter,
        )
        assertEquals(
            PerformanceCountView("Total des locations", "18M\u00A0FCFA", true),
            older.types[0].counts.single { it.label == PerformanceCopy.TOTAL_RENTAL },
        )
        assertTrue(older.types[0].counts.none { it.label == PerformanceCopy.COMMISSIONS })
        assertTrue(older.types[1].counts.none { it.label == PerformanceCopy.COMMISSIONS })
    }

    @Test
    fun `AC2 - the total changes with the selected period and follows the closed count`() {
        val recent = PerformanceViews.of(listOf(RENTAL_12M, SALE_12M), AgentStatsPeriod.LAST_12_MONTHS, formatter)
        val all = PerformanceViews.of(listOf(RENTAL_ALL_TIME, SALE_ALL_TIME), AgentStatsPeriod.ALL_TIME, formatter)

        assertEquals(
            PerformanceCountView("Clôturés", "4"),
            recent.types[0].counts.single { it.label == PerformanceCopy.CLOSED },
        )
        assertEquals(
            PerformanceCountView("Total des locations", "18M\u00A0FCFA", true),
            recent.types[0].counts.single { it.label == PerformanceCopy.TOTAL_RENTAL },
        )
        assertEquals(
            PerformanceCountView("Total des ventes", "125M\u00A0FCFA", true),
            recent.types[1].counts.single { it.label == PerformanceCopy.TOTAL_SALE },
        )
        assertEquals(
            PerformanceCountView("Clôturés", "2"),
            recent.types[1].counts.single { it.label == PerformanceCopy.CLOSED },
        )

        assertEquals(
            PerformanceCountView("Clôturés", "6"),
            all.types[0].counts.single { it.label == PerformanceCopy.CLOSED },
        )
        assertEquals(
            PerformanceCountView("Total des locations", "27M\u00A0FCFA", true),
            all.types[0].counts.single { it.label == PerformanceCopy.TOTAL_RENTAL },
        )
        assertEquals(
            PerformanceCountView("Commissions", "1M\u00A0FCFA", true),
            all.types[0].counts.single { it.label == PerformanceCopy.COMMISSIONS },
        )
        assertEquals(
            PerformanceCountView("Clôturés", "2"),
            all.types[1].counts.single { it.label == PerformanceCopy.CLOSED },
        )
        assertEquals(
            PerformanceCountView("Total des ventes", "125M\u00A0FCFA", true),
            all.types[1].counts.single { it.label == PerformanceCopy.TOTAL_SALE },
        )
    }

    @Test
    fun `AC3 - zero closed shows the formatted zero total while an inactive type omits it`() {
        val view = PerformanceViews.of(
            listOf(VISITS_ONLY, ZERO_SALE),
            AgentStatsPeriod.LAST_12_MONTHS,
            formatter,
        )

        val rental = view.types[0]
        assertTrue(rental.active)
        assertEquals(
            PerformanceCountView("Total des locations", "0\u00A0FCFA", true),
            rental.counts.single { it.label == PerformanceCopy.TOTAL_RENTAL },
        )
        assertEquals(
            PerformanceCountView("Commissions", "0\u00A0FCFA", true),
            rental.counts.single { it.label == PerformanceCopy.COMMISSIONS },
        )
        assertEquals(
            listOf("—", "—", "—"),
            rental.rates.take(3).map { it.value },
        )
        assertEquals(
            listOf("0 sur 0", "0 sur 0", "0 sur 0"),
            rental.rates.take(3).map { it.count },
        )

        val sale = view.types[1]
        assertFalse(sale.active)
        assertEquals(emptyList(), sale.counts)
        assertTrue(sale.counts.none { it.total })
    }

    @Test
    fun `AC4 - an omitted closedDealsValue omits the total row instead of a false zero`() {
        val view = PerformanceViews.of(
            listOf(RENTAL_12M.copy(closedDealsValue = null, earnedCommissions = null)),
            AgentStatsPeriod.LAST_12_MONTHS,
            formatter,
        )

        val rental = view.types[0]
        assertTrue(rental.active)
        assertEquals(5, rental.counts.size)
        assertTrue(rental.counts.none { it.total })
        assertTrue(rental.counts.none { it.label.startsWith("Total des") })
        assertTrue(rental.counts.none { it.label == PerformanceCopy.COMMISSIONS })
        assertTrue(rental.counts.none { it.value.contains("0\u00A0FCFA") })
    }

    @Test
    fun `AC6 - inactive type and empty period are marked`() {
        val partial = PerformanceViews.of(
            listOf(RENTAL_12M, ZERO_SALE),
            AgentStatsPeriod.LAST_12_MONTHS,
            formatter,
        )
        assertFalse(partial.emptyPeriod)
        assertTrue(partial.types[0].active)
        assertFalse(partial.types[1].active)
        assertEquals(emptyList(), partial.types[1].rates)
        assertEquals(emptyList(), partial.types[1].counts)

        val empty = PerformanceViews.of(
            listOf(ZERO_RENTAL, ZERO_SALE),
            AgentStatsPeriod.LAST_12_MONTHS,
            formatter,
        )
        assertTrue(empty.emptyPeriod)
        assertFalse(empty.types.any { it.active })
        assertEquals(listOf("Location", "Vente"), empty.types.map { it.label })
        assertEquals(
            listOf(
                PerformancePeriodLinkView("12 derniers mois", "/performance", true),
                PerformancePeriodLinkView("Tout le temps", "/performance?period=all", false),
            ),
            empty.periods,
        )
    }

    @Test
    fun `AC7 - null performances build the unavailable view with the period retry URL`() {
        val view = PerformanceViews.of(null, AgentStatsPeriod.LAST_12_MONTHS, formatter)

        assertTrue(view.unavailable)
        assertEquals(emptyList(), view.periods)
        assertEquals(emptyList(), view.types)
        assertFalse(view.emptyPeriod)
        assertEquals("/performance", view.retryUrl)

        assertEquals(
            "/performance?period=all",
            PerformanceViews.of(null, AgentStatsPeriod.ALL_TIME, formatter).retryUrl,
        )
    }

    @Test
    fun `zero denominator - a dash with 0 sur 0`() {
        val view = PerformanceViews.of(
            listOf(VISITS_ONLY, ZERO_SALE),
            AgentStatsPeriod.LAST_12_MONTHS,
            formatter,
        )

        val rental = view.types[0]
        assertTrue(rental.active)
        assertEquals("—", rental.rates[0].value)
        assertEquals("0 sur 0", rental.rates[0].count)
        assertEquals("—", rental.rates[1].value)
        assertEquals("0 sur 0", rental.rates[1].count)
        assertEquals("—", rental.rates[2].value)
        assertEquals("0 sur 0", rental.rates[2].count)
        assertEquals("50\u00A0%", rental.rates[3].value)
        assertEquals("2 sur 4", rental.rates[3].count)
    }

    @Test
    fun `fixed order and missing type filled with zeros`() {
        val view = PerformanceViews.of(listOf(SALE_12M), AgentStatsPeriod.LAST_12_MONTHS, formatter)

        assertEquals(listOf("Location", "Vente"), view.types.map { it.label })
        assertFalse(view.types[0].active)
        assertEquals(emptyList(), view.types[0].rates)
        assertEquals(emptyList(), view.types[0].counts)
        assertTrue(view.types[1].active)

        val reversed = PerformanceViews.of(listOf(SALE_12M, RENTAL_12M), AgentStatsPeriod.LAST_12_MONTHS, formatter)
        assertEquals(listOf(ListingType.RENTAL, ListingType.SALE), reversed.types.map { it.listingType })
    }

    @Test
    fun `all time marks Tout le temps current`() {
        val view = PerformanceViews.of(
            listOf(RENTAL_ALL_TIME, SALE_ALL_TIME),
            AgentStatsPeriod.ALL_TIME,
            formatter,
        )

        assertEquals(AgentStatsPeriod.ALL_TIME, view.period)
        assertEquals(
            listOf(
                PerformancePeriodLinkView("12 derniers mois", "/performance", false),
                PerformancePeriodLinkView("Tout le temps", "/performance?period=all", true),
            ),
            view.periods,
        )
        assertEquals("80\u00A0%", view.types[0].rates[0].value)
        assertEquals("12 sur 15", view.types[0].rates[0].count)
    }
}

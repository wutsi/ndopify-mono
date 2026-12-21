package com.wutsi.ndopify.npc.ui.performance

import com.wutsi.ndopify.agent.dto.AgentStats
import com.wutsi.ndopify.agent.dto.AgentStatsPeriod
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.npc.service.TenantFixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PerformanceRulesTest {
    private val formatter = TenantFixtures.FORMATTER

    @Test
    fun `AC4 - ?period=all selects all time while default, 12m and unknown select 12 months`() {
        assertEquals(AgentStatsPeriod.ALL_TIME, PerformanceRules.period("all"))
        assertEquals(AgentStatsPeriod.LAST_12_MONTHS, PerformanceRules.period(null))
        assertEquals(AgentStatsPeriod.LAST_12_MONTHS, PerformanceRules.period("12m"))
        assertEquals(AgentStatsPeriod.LAST_12_MONTHS, PerformanceRules.period("unknown"))
        assertEquals("/performance", PerformanceRules.url(AgentStatsPeriod.LAST_12_MONTHS))
        assertEquals("/performance?period=all", PerformanceRules.url(AgentStatsPeriod.ALL_TIME))
    }

    @Test
    fun `percent - whole percentage rounded half-up, null at zero denominator`() {
        assertEquals(78, PerformanceRules.percent(7, 9))
        assertEquals(57, PerformanceRules.percent(4, 7))
        assertEquals(14, PerformanceRules.percent(1, 7))
        assertEquals(13, PerformanceRules.percent(1, 8))
        assertEquals(38, PerformanceRules.percent(3, 8))
        assertEquals(50, PerformanceRules.percent(1, 2))
        assertEquals(100, PerformanceRules.percent(11, 11))
        assertEquals(0, PerformanceRules.percent(0, 5))
        assertNull(PerformanceRules.percent(0, 0))
    }

    @Test
    fun `rate - a formatted percentage or a dash at zero denominator`() {
        assertEquals("78\u00A0%", PerformanceRules.rate(7, 9, formatter))
        assertEquals("57\u00A0%", PerformanceRules.rate(4, 7, formatter))
        assertEquals("0\u00A0%", PerformanceRules.rate(0, 5, formatter))
        assertEquals("100\u00A0%", PerformanceRules.rate(11, 11, formatter))
        assertEquals("—", PerformanceRules.rate(0, 0, formatter))
    }

    @Test
    fun `AC1 - closedDealsValue formats as short tenant money and is omitted when null`() {
        assertEquals("18M\u00A0FCFA", PerformanceRules.total(18_000_000L, formatter))
        assertEquals("1,2M\u00A0FCFA", PerformanceRules.total(1_200_000L, formatter))
        assertEquals("0\u00A0FCFA", PerformanceRules.total(0L, formatter))
        assertNull(PerformanceRules.total(null, formatter))
    }

    @Test
    fun `fraction - the count through the tenant formatter`() {
        assertEquals("7 sur 9", PerformanceRules.fraction(7, 9, formatter))
        assertEquals("0 sur 0", PerformanceRules.fraction(0, 0, formatter))
        assertEquals("1\u00A0200 sur 2\u00A0300", PerformanceRules.fraction(1200, 2300, formatter))
    }

    @Test
    fun `byType - Location then Vente, missing row zero-filled and unknown types ignored`() {
        val rental = AgentStats(listingType = ListingType.RENTAL, answeredOffers = 9)
        val sale = AgentStats(listingType = ListingType.SALE, answeredOffers = 6)
        val unknown = AgentStats(listingType = ListingType.UNKNOWN, answeredOffers = 3)

        assertEquals(
            listOf(ListingType.RENTAL, ListingType.SALE),
            PerformanceRules.byType(listOf(unknown, sale, rental)).map { it.listingType },
        )
        val filled = PerformanceRules.byType(listOf(sale))
        assertEquals(listOf(ListingType.RENTAL, ListingType.SALE), filled.map { it.listingType })
        assertEquals(0, filled[0].answeredOffers)
        assertEquals(sale, filled[1])
        assertEquals(
            listOf(ListingType.RENTAL, ListingType.SALE),
            PerformanceRules.byType(null).map { it.listingType },
        )
    }

    @Test
    fun `active - answered assignments, mandates taken on or assigned visits`() {
        val inactive = AgentStats(listingType = ListingType.RENTAL)
        assertFalse(PerformanceRules.active(inactive))
        assertTrue(PerformanceRules.active(inactive.copy(answeredAssignments = 1)))
        assertTrue(PerformanceRules.active(inactive.copy(mandatesTakenOn = 1)))
        assertTrue(PerformanceRules.active(inactive.copy(assignedVisits = 1)))
        assertFalse(PerformanceRules.active(inactive.copy(completedVisits = 1)))
    }

    @Test
    fun `AC2 - the fallback reads the deprecated fields when the assignment fields are absent`() {
        val legacy = AgentStats(
            listingType = ListingType.RENTAL,
            answeredOffers = 9,
            acceptedOffers = 7,
        )

        assertEquals(9, PerformanceRules.answered(legacy))
        assertEquals(7, PerformanceRules.accepted(legacy))
        assertTrue(PerformanceRules.active(legacy))
    }

    @Test
    fun `AC2 - the assignment fields win when both pairs are present`() {
        val current = AgentStats(
            listingType = ListingType.RENTAL,
            answeredOffers = 99,
            answeredAssignments = 1,
            acceptedOffers = 99,
            acceptedAssignments = 1,
        )

        assertEquals(1, PerformanceRules.answered(current))
        assertEquals(1, PerformanceRules.accepted(current))
    }
}

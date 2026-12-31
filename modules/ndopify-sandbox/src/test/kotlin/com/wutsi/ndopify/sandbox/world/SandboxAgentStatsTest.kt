package com.wutsi.ndopify.sandbox.world

import com.wutsi.ndopify.agent.dto.AgentStatsPeriod
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.MandateStatus
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SandboxAgentStatsTest {
    private val clock = Clock.fixed(Instant.parse("2026-12-18T22:30:00Z"), ZoneOffset.UTC)
    private val world = SandboxWorld(clock)
    private val mandates = SandboxMandates(world, Personas(world))
    private val listings = SandboxListings(world, mandates)
    private val visitsAndOffers = SandboxVisitsAndOffers(world, mandates, listings)
    private val stats = SandboxAgentStats(world, mandates, listings, visitsAndOffers)

    private fun rows(period: AgentStatsPeriod = AgentStatsPeriod.LAST_12_MONTHS) =
        stats.of(Personas.BUSY_AGENT_ID, period)

    @Test
    fun `AC7 - the busy agent's commissions total per type comes from its recorded Earned commissions`() {
        val rental = rows().first()
        val sale = rows().last()

        // 3029 (co-brokered listing, earned 150 000) + 3033 (buyer's rental, earned 392 000), the no-rate 3031 none
        assertEquals(542_000L, rental.earnedCommissions)
        // 3027 and 3028, the same-agent close, 12 000 000 each
        assertEquals(24_000_000L, sale.earnedCommissions)
        assertEquals(ListingType.RENTAL, rental.listingType)
        assertEquals(ListingType.SALE, sale.listingType)
        assertEquals(rental.earnedCommissions, rows(AgentStatsPeriod.ALL_TIME).first().earnedCommissions)
        assertEquals(sale.earnedCommissions, rows(AgentStatsPeriod.ALL_TIME).last().earnedCommissions)
    }

    @Test
    fun `AC7 - the busy agent's counts follow the server's definitions over its world`() {
        val rental = rows().first()
        val sale = rows().last()

        assertTrue(rental.answeredAssignments > 0 && rental.acceptedAssignments > 0)
        assertTrue(sale.answeredAssignments > 0 && sale.acceptedAssignments > 0)
        assertEquals(rental.mandatesTakenOn, rental.inProgressMandates + rental.cancelledMandates + rental.closedMandates)
        assertEquals(sale.mandatesTakenOn, sale.inProgressMandates + sale.cancelledMandates + sale.closedMandates)
        // 3029 and 3033 closed with an accepted assignment (the chat-onboarded 3031 has none); 3027 and 3028 for the sale
        assertEquals(2, rental.closedMandates)
        assertEquals(2, sale.closedMandates)
        assertEquals(545_000L, rental.closedDealsValue)
        assertEquals(480_000_000L, sale.closedDealsValue)

        // The chat-onboarded closed rental listing 3031 states no rate: no contract, no recorded Earned commission
        val noRate = mandates.mandates.single { it.id == SandboxMandates.CLOSED_NO_RATE_LISTING }
        assertEquals(MandateStatus.CLOSED, noRate.status)
        assertNull(noRate.contractId)
        assertNull(noRate.earnedCommission)
    }

    @Test
    fun `AC7 - the new agent reads zero-filled inactive rows`() {
        val rows = stats.of(Personas.NEW_AGENT_ID, AgentStatsPeriod.LAST_12_MONTHS)

        assertEquals(listOf(ListingType.RENTAL, ListingType.SALE), rows.map { it.listingType })
        rows.forEach { row ->
            assertEquals(0, row.answeredAssignments)
            assertEquals(0, row.mandatesTakenOn)
            assertEquals(0, row.assignedVisits)
            assertEquals(0L, row.closedDealsValue)
            assertEquals(0L, row.earnedCommissions)
        }
    }
}

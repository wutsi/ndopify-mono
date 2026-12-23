package com.wutsi.ndopify.visit.server.mail

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.visit.server.domain.VisitEntity
import kotlin.test.Test
import kotlin.test.assertEquals

class VisitCalendarAttendeesTest {
    private val customer = CustomerEntity(
        id = 10L,
        party = PartyEntity(id = 100L, email = "ray.sponsible@gmail.com"),
    )
    private val agentA = AgentEntity(
        id = 20L,
        party = PartyEntity(id = 200L, email = "kim.possible@gmail.com"),
    )
    private val agentB = AgentEntity(
        id = 30L,
        party = PartyEntity(id = 300L, email = "john.doe@gmail.com"),
    )
    private val owner = CustomerEntity(
        id = 11L,
        party = PartyEntity(id = 400L, email = "alice@gmail.com"),
    )
    private val ownInventory = ListingEntity(id = 101L, agent = agentA)
    private val coBrokerage = ListingEntity(id = 101L, agent = agentB)
    private val visit = VisitEntity(id = 1L, tenantId = 1L, listingId = 101L, agentId = 20L, customerId = 10L)

    @Test
    fun `AC2 - the customer's copy lists the customer and their agent`() {
        assertEquals(
            listOf("ray.sponsible@gmail.com", "kim.possible@gmail.com"),
            VisitCalendarAttendees.customer(customer, agentA),
        )
    }

    @Test
    fun `AC2 - Agent A's copy lists A and the customer in own-inventory`() {
        assertEquals(
            listOf("kim.possible@gmail.com", "ray.sponsible@gmail.com"),
            VisitCalendarAttendees.agent(visit, customer, agentA, ownInventory),
        )
    }

    @Test
    fun `AC2 - Agent A's copy adds the listing agent in co-brokerage`() {
        assertEquals(
            listOf("kim.possible@gmail.com", "ray.sponsible@gmail.com", "john.doe@gmail.com"),
            VisitCalendarAttendees.agent(visit, customer, agentA, coBrokerage),
        )
    }

    @Test
    fun `AC2 - the listing agent's copy lists B and A only, never the customer`() {
        assertEquals(
            listOf("john.doe@gmail.com", "kim.possible@gmail.com"),
            VisitCalendarAttendees.listingAgent(coBrokerage, agentA),
        )
    }

    @Test
    fun `AC2 - the owner's copy lists the owner and the listing agent only`() {
        assertEquals(
            listOf("alice@gmail.com", "john.doe@gmail.com"),
            VisitCalendarAttendees.owner(owner, coBrokerage),
        )
    }

    @Test
    fun `AC2 - a blank address is left out`() {
        assertEquals(
            listOf("kim.possible@gmail.com", "ray.sponsible@gmail.com"),
            VisitCalendarAttendees.agent(visit, customer, agentA, ListingEntity(id = 101L)),
        )
    }
}

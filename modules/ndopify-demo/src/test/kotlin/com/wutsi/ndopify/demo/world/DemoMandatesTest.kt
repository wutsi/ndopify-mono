package com.wutsi.ndopify.demo.world

import com.wutsi.ndopify.contract.dto.ContractPartyRole
import com.wutsi.ndopify.contract.dto.ContractStatus
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.mandate.dto.MandateStatus
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DemoMandatesTest {
    private val clock = Clock.fixed(Instant.parse("2026-03-10T09:00:00Z"), ZoneOffset.UTC)
    private val world = DemoWorld(clock)
    private val mandates = DemoMandates(world, Personas(world))

    @Test
    fun `AC8 - the busy agent's dates are relative to the start`() {
        val start = world.startedAt
        val offer = mandates.assignments.single { it.id == DemoMandates.PENDING_ASSIGNMENT }
        assertTrue(offer.expiresAt.toInstant().isAfter(start))
        assertTrue(offer.expiresAt.toInstant().isBefore(start.plus(Duration.ofHours(24))))

        mandates.contracts.forEach { contract ->
            assertTrue(contract.signedAt!!.toInstant().isBefore(start), contract.id)
            assertTrue(contract.validUntil!!.toInstant().isAfter(start), contract.id)
        }
    }

    @Test
    fun `AC8 - the busy agent's world is synthetic`() {
        mandates.customers.forEach { customer ->
            assertTrue(customer.party.lastName.endsWith("(démo)"), customer.party.lastName)
            assertTrue(customer.party.email.endsWith("@demo.invalid"), customer.party.email)
            assertTrue(Regex("^\\+23769900000[0-9]$").matches(customer.whatsappNumber!!), customer.whatsappNumber)
        }
        mandates.contracts.flatMap { it.parties }.forEach { party ->
            assertTrue(party.legalName.endsWith("(démo)"), party.legalName)
            assertTrue(party.legalEmail.endsWith("@demo.invalid"), party.legalEmail)
        }
    }

    @Test
    fun `AC8 - every mandate's city and neighbourhoods are demo locations`() {
        val ids = DemoLocations.all.map { it.id }.toSet()
        mandates.mandates.forEach { mandate ->
            assertTrue(mandate.cityId in ids, "${mandate.id}")
            assertTrue(ids.containsAll(mandate.neighborhoodIds), "${mandate.id}")
        }
    }

    @Test
    fun `AC8 - each approved mandate has a signed contract and an accepted assignment`() {
        val approved = mandates.mandates.filter { it.status == MandateStatus.APPROVED }
        assertEquals(listOf(DemoMandates.APPROVED_SALE, DemoMandates.APPROVED_RENTAL), approved.map { it.id })

        approved.forEach { mandate ->
            assertEquals(Personas.BUSY_AGENT_ID, mandate.agentId)
            val contract = mandates.contracts.single { it.id == mandate.contractId }
            assertEquals(ContractStatus.SIGNED, contract.status)
            assertEquals(6, contract.durationMonths)
            assertTrue(contract.commissionRate!! in 1.0..20.0)
            assertEquals(mandate.visitFee, contract.visitFee)
            assertEquals(
                setOf(ContractPartyRole.MANDATOR, ContractPartyRole.AGENT),
                contract.parties.map { it.role }.toSet(),
            )
            assertTrue(contract.parties.all { it.signed })
            assertEquals(
                mandate.customerId,
                contract.parties.single { it.role == ContractPartyRole.MANDATOR }.partyId,
            )
            assertEquals(
                Personas.BUSY_AGENT_ID,
                contract.parties.single { it.role == ContractPartyRole.AGENT }.partyId,
            )

            val accepted = mandates.assignments.single { it.mandateId == mandate.id }
            assertEquals(AssignmentStatus.ACCEPTED, accepted.status)
            assertTrue(accepted.createdAt.before(mandate.approvedAt))
        }
    }

    @Test
    fun `AC8 - the offered mandate has no agent and one pending assignment to the busy agent`() {
        val offered = mandates.mandates.single { it.id == DemoMandates.OFFERED }
        assertEquals(MandateStatus.PENDING_ASSIGNMENT, offered.status)
        assertNull(offered.agentId)
        assertNull(offered.contractId)
        assertNull(offered.nationality)

        val offers = mandates.assignments.filter { it.mandateId == offered.id }
        assertEquals(listOf(DemoMandates.PENDING_ASSIGNMENT), offers.map { it.id })
        assertEquals(AssignmentStatus.PENDING, offers.single().status)
        assertEquals(Personas.BUSY_AGENT_ID, offers.single().agentId)
    }

    @Test
    fun `AC6 - the sale's owner check is verified and its co-brokerage share follows the server's formula`() {
        assertEquals("VERIFIED", mandates.ownership(DemoMandates.APPROVED_SALE)!!.status.name)
        assertNull(mandates.ownership(DemoMandates.APPROVED_RENTAL))

        val share = mandates.coBrokerage(DemoMandates.APPROVED_SALE)!!
        val sale = mandates.mandates.single { it.id == DemoMandates.APPROVED_SALE }
        val rate = mandates.contracts.single { it.id == sale.contractId }.commissionRate!!
        assertEquals(50, share.rate)
        assertEquals(sale.price.amount, share.base!!.amount)
        assertEquals(Math.round(rate * share.rate * sale.price.amount / 10_000), share.amount!!.amount)
        assertNull(mandates.coBrokerage(DemoMandates.APPROVED_RENTAL))
    }

    @Test
    fun `the summaries copy their full DTO's fields`() {
        val sale = mandates.mandates.single { it.id == DemoMandates.APPROVED_SALE }
        val summary = mandates.summary(sale)
        assertEquals(sale.id, summary.id)
        assertEquals(sale.contractId, summary.contractId)
        assertEquals(sale.price, summary.price)
        assertEquals(sale.neighborhoodIds, summary.neighborhoodIds)

        val offer = mandates.assignments.first()
        assertEquals(offer.expiresAt, mandates.summary(offer).expiresAt)
        assertEquals(offer.status, mandates.summary(offer).status)
    }
}

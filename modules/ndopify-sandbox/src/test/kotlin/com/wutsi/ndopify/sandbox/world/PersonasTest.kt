package com.wutsi.ndopify.sandbox.world

import com.wutsi.ndopify.agent.dto.ExperienceLevel
import com.wutsi.ndopify.party.dto.KycStatus
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class PersonasTest {
    private val world = SandboxWorld(Clock.fixed(Instant.parse("2026-03-10T09:00:00Z"), ZoneOffset.UTC))
    private val personas = Personas(world)

    @Test
    fun `AC8 - the existing personas are unchanged`() {
        val new = personas.byKey(Personas.NEW_AGENT)!!
        assertEquals(1001L, new.agent!!.id)
        assertEquals("Nadine", new.agent!!.party.firstName)
        assertEquals("Nouvelle (démo)", new.agent!!.party.lastName)

        val rejected = personas.byKey(Personas.REJECTED_AGENT)!!
        assertEquals(1002L, rejected.agent!!.id)
        assertEquals("Rémi", rejected.agent!!.party.firstName)
        assertEquals("Refusé (démo)", rejected.agent!!.party.lastName)

        listOf(new, rejected).forEach { persona ->
            assertEquals(world.daysAgo(2), persona.agent!!.joinedAt)
            assertEquals(world.daysAgo(2), persona.user.createdAt)
            assertEquals(ExperienceLevel.NOVICE, persona.agent!!.experienceLevel)
            assertEquals(listOf(SandboxLocations.AKWA), persona.agent!!.neighborhoodIds)
        }
    }

    @Test
    fun `AC1 - the busy agent is a verified agent`() {
        val busy = personas.byKey("busy-agent")!!
        assertEquals(1003L, busy.agent!!.id)
        assertEquals(1003L, busy.user.id)
        assertEquals(KycStatus.VERIFIED, busy.agent!!.party.kycStatus)
        assertEquals(KycStatus.VERIFIED, busy.kycCase!!.status)
        assertTrue(busy.agent!!.party.lastName.endsWith("(démo)"))
        assertTrue(busy.agent!!.party.email.endsWith("@demo.invalid"))
        assertEquals("+237699000003", busy.agent!!.whatsappNumber)
        assertEquals(world.daysAgo(180), busy.agent!!.joinedAt)
        assertTrue(busy.agent!!.experienceLevel > ExperienceLevel.NOVICE)
    }

    @Test
    fun `AC9 - the contract party is customer 2003's party, with no agent`() {
        val persona = personas.byKey(Personas.CONTRACT_PARTY)!!
        assertEquals(2003L, persona.user.id)
        assertEquals(2003L, persona.party.id)
        assertNull(persona.agent)
        assertNull(persona.kycCase)
        assertEquals(ApplicationCode.E_SIGNATURE, persona.application)
        assertSame(persona.party, persona.user.party)

        val customer = SandboxMandates(world, personas).customers.single { it.id == SandboxMandates.TENANT_CUSTOMER }
        assertSame(persona.party, customer.party)
        assertEquals("Marc", customer.party.firstName)
        assertEquals("Locataire (démo)", customer.party.lastName)
        assertEquals("marc.locataire@demo.invalid", customer.party.email)
        assertEquals(world.daysAgo(10), customer.party.createdAt)
        assertEquals(world.daysAgo(10), customer.createdAt)
        assertEquals("+237699000006", customer.whatsappNumber)
    }

    @Test
    fun `AC9 - the agents keep Partner Central`() {
        listOf(Personas.NEW_AGENT, Personas.REJECTED_AGENT, Personas.BUSY_AGENT).forEach { key ->
            val persona = personas.byKey(key)!!
            assertEquals(ApplicationCode.PARTNER_CENTRAL, persona.application, key)
            assertSame(persona.agent!!.party, persona.party, key)
        }
    }
}

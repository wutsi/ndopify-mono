package com.wutsi.ndopify.demo.world

import com.wutsi.ndopify.agent.dto.ExperienceLevel
import com.wutsi.ndopify.party.dto.KycStatus
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PersonasTest {
    private val world = DemoWorld(Clock.fixed(Instant.parse("2026-03-10T09:00:00Z"), ZoneOffset.UTC))
    private val personas = Personas(world)

    @Test
    fun `AC8 - the existing personas are unchanged`() {
        val new = personas.byKey(Personas.NEW_AGENT)!!
        assertEquals(1001L, new.agent.id)
        assertEquals("Nadine", new.agent.party.firstName)
        assertEquals("Nouvelle (démo)", new.agent.party.lastName)

        val rejected = personas.byKey(Personas.REJECTED_AGENT)!!
        assertEquals(1002L, rejected.agent.id)
        assertEquals("Rémi", rejected.agent.party.firstName)
        assertEquals("Refusé (démo)", rejected.agent.party.lastName)

        listOf(new, rejected).forEach { persona ->
            assertEquals(world.daysAgo(2), persona.agent.joinedAt)
            assertEquals(world.daysAgo(2), persona.user.createdAt)
            assertEquals(ExperienceLevel.NOVICE, persona.agent.experienceLevel)
            assertEquals(listOf(DemoLocations.AKWA), persona.agent.neighborhoodIds)
        }
    }

    @Test
    fun `AC1 - the busy agent is a verified agent`() {
        val busy = personas.byKey("busy-agent")!!
        assertEquals(1003L, busy.agent.id)
        assertEquals(1003L, busy.user.id)
        assertEquals(KycStatus.VERIFIED, busy.agent.party.kycStatus)
        assertEquals(KycStatus.VERIFIED, busy.kycCase!!.status)
        assertTrue(busy.agent.party.lastName.endsWith("(démo)"))
        assertTrue(busy.agent.party.email.endsWith("@demo.invalid"))
        assertEquals("+237699000003", busy.agent.whatsappNumber)
        assertEquals(world.daysAgo(180), busy.agent.joinedAt)
        assertTrue(busy.agent.experienceLevel > ExperienceLevel.NOVICE)
    }
}

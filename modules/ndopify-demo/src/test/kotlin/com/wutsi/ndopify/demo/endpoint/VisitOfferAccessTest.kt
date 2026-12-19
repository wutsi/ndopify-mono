package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.demo.security.DemoAuthenticationFilter
import com.wutsi.ndopify.demo.security.DemoPrincipal
import com.wutsi.ndopify.demo.world.DemoListings
import com.wutsi.ndopify.demo.world.DemoMandates
import com.wutsi.ndopify.demo.world.DemoVisitsAndOffers
import com.wutsi.ndopify.demo.world.DemoWorld
import com.wutsi.ndopify.demo.world.Personas
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import org.springframework.mock.web.MockHttpServletRequest
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class VisitOfferAccessTest {
    private val clock = Clock.fixed(Instant.parse("2026-12-18T10:00:00Z"), ZoneOffset.UTC)
    private val world = DemoWorld(clock)
    private val personas = Personas(world)
    private val mandates = DemoMandates(world, personas)
    private val listings = DemoListings(world, mandates)
    private val offers = DemoVisitsAndOffers(world, mandates, listings)
    private val request = MockHttpServletRequest()

    private fun access(clock: Clock = this.clock): VisitOfferAccess {
        val current = CurrentPersona(personas, request)
        val mandateAccess = MandateAccess(current, mandates)
        return VisitOfferAccess(current, mandates, mandateAccess, ListingAccess(mandateAccess, listings), offers, clock)
    }

    private fun signInAs(partyId: Long) {
        request.setAttribute(DemoAuthenticationFilter.PRINCIPAL, DemoPrincipal(partyId, partyId, ApplicationCode.E_SIGNATURE))
    }

    @Test
    fun `AC8 - a link for another buyer is refused`() {
        // Paul Vendeur (démo)'s party, from the e-signature portal: a customer, but not this offer's buyer
        signInAs(2001)

        val ex = assertFailsWith<AccessDeniedException> { access().readLink(DemoVisitsAndOffers.SENT_OFFER_LINK) }
        assertEquals(ErrorCode.OFFER_ACCESS_DENIED, ex.code)
    }

    @Test
    fun `AC8 - an answer past the deadline is refused`() {
        signInAs(Personas.CONTRACT_PARTY_ID)
        val hash = offers.contentHash(offers.offer(DemoVisitsAndOffers.SENT_OFFER)!!)

        val late = access(Clock.offset(clock, Duration.ofDays(DemoVisitsAndOffers.BUYER_TTL_DAYS)))
        val ex = assertFailsWith<ConflictException> { late.answerLink(DemoVisitsAndOffers.SENT_OFFER_LINK, hash) }
        assertEquals(ErrorCode.OFFER_EXPIRED, ex.code)
    }
}

package com.wutsi.ndopify.offer.server.service

import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.ForbiddenException
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.security.dto.JwtPrincipal
import com.wutsi.ndopify.security.server.service.CallerService
import org.junit.jupiter.api.BeforeEach
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * Who may read or act on an offer after the handoff: A (the search agent) reads and writes, B (the listing agent)
 * reads only, the owner and the buyer answer from the e-signature portal, and an admin reads without ever acting.
 */
class OfferAccessServiceTest {
    private val callerService = mock<CallerService>()
    private val customerService = mock<CustomerService>()
    private val agentService = mock<AgentService>()
    private val principal = mock<JwtPrincipal>()
    private val service = OfferAccessService(callerService, customerService, agentService)

    // The buyer is customer 10 (party 100); the owner is customer 30 (party 300). A is agent 20 (party 200); B is
    // agent 40 (party 400), the listing's agent.
    private val offer = OfferEntity(
        mandate = MandateEntity(id = 1L, customerId = 10L, agentId = 20L),
        listing = ListingEntity(
            id = 101L,
            mandate = MandateEntity(id = 10L, customerId = 30L, agentId = 40L),
            agent = AgentEntity(id = 40L),
        ),
    )

    @BeforeEach
    fun setUp() {
        doReturn(principal).whenever(callerService).getPrincipal()
        doReturn(CustomerEntity(id = 10L, party = PartyEntity(id = 100L)))
            .whenever(customerService).findByIdOrNull(10L)
        doReturn(CustomerEntity(id = 30L, party = PartyEntity(id = 300L)))
            .whenever(customerService).findByIdOrNull(30L)
        doReturn(AgentEntity(id = 20L)).whenever(agentService).findByPartyIdOrNull(200L)
        doReturn(AgentEntity(id = 40L)).whenever(agentService).findByPartyIdOrNull(400L)
        doReturn(AgentEntity(id = 50L)).whenever(agentService).findByPartyIdOrNull(500L)
        application(ApplicationCode.PARTNER_CENTRAL)
    }

    @Test
    fun `the search agent reads and writes`() {
        caller(partyId = 200L)

        assertEquals(OfferReadRole.SEARCH_AGENT, service.ensureCanRead(offer))
        service.ensureIsSearchAgent(offer)

        val ex = assertFailsWith<ForbiddenException> { service.ensureIsListingAgent(offer) }
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, ex.error.code)
    }

    @Test
    fun `the listing agent reads but not writes`() {
        caller(partyId = 400L)

        assertEquals(OfferReadRole.LISTING_AGENT, service.ensureCanRead(offer))
        service.ensureIsListingAgent(offer)

        val ex = assertFailsWith<ForbiddenException> { service.ensureIsSearchAgent(offer) }
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, ex.error.code)
    }

    @Test
    fun `the owner signs from e-signature`() {
        application(ApplicationCode.E_SIGNATURE)
        caller(partyId = 300L)

        assertEquals(30L, service.ensureIsOwner(offer).id)
        val party = service.ensureIsParty(offer)
        assertEquals(OfferSignatureRole.OWNER, party.role)
        assertEquals(30L, party.customer.id)

        val ex = assertFailsWith<ForbiddenException> { service.ensureIsBuyer(offer) }
        assertEquals(ErrorCode.OFFER_ACCESS_DENIED, ex.error.code)
    }

    @Test
    fun `the buyer signs from e-signature`() {
        application(ApplicationCode.E_SIGNATURE)
        caller(partyId = 100L)

        assertEquals(10L, service.ensureIsBuyer(offer).id)
        val party = service.ensureIsParty(offer)
        assertEquals(OfferSignatureRole.BUYER, party.role)
        assertEquals(10L, party.customer.id)

        val ex = assertFailsWith<ForbiddenException> { service.ensureIsOwner(offer) }
        assertEquals(ErrorCode.OFFER_ACCESS_DENIED, ex.error.code)
    }

    @Test
    fun `an admin reads but never acts`() {
        doReturn(true).whenever(callerService).isAdmin(principal)

        assertEquals(OfferReadRole.ADMIN, service.ensureCanRead(offer))

        val actions: List<() -> Unit> = listOf(
            { service.ensureIsSearchAgent(offer) },
            { service.ensureIsListingAgent(offer) },
        )
        actions.forEach { action ->
            val ex = assertFailsWith<ForbiddenException> { action() }
            assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, ex.error.code)
        }

        val ex = assertFailsWith<ForbiddenException> { service.ensureIsParty(offer) }
        assertEquals(ErrorCode.OFFER_ACCESS_DENIED, ex.error.code)
    }

    @Test
    fun `another agent is refused`() {
        caller(partyId = 500L)

        val reads = assertFailsWith<ForbiddenException> { service.ensureCanRead(offer) }
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, reads.error.code)

        val actions: List<() -> Unit> = listOf(
            { service.ensureIsSearchAgent(offer) },
            { service.ensureIsListingAgent(offer) },
        )
        actions.forEach { action ->
            val ex = assertFailsWith<ForbiddenException> { action() }
            assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, ex.error.code)
        }
    }

    @Test
    fun `either agent may resend the offer's e-mail once an answer is awaited`() {
        caller(partyId = 200L) // A, the search agent
        service.ensureIsOfferAgent(offer.copy(status = OfferStatus.AWAITING_BUYER))

        caller(partyId = 400L) // B, the listing agent
        service.ensureIsOfferAgent(offer.copy(status = OfferStatus.WITH_OWNER))

        val ex = assertFailsWith<ForbiddenException> {
            service.ensureIsOfferAgent(offer.copy(status = OfferStatus.DRAFT))
        }
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, ex.error.code)
    }

    @Test
    fun `an admin and another agent may not resend the offer's e-mail`() {
        doReturn(true).whenever(callerService).isAdmin(principal)
        val admin = assertFailsWith<ForbiddenException> {
            service.ensureIsOfferAgent(offer.copy(status = OfferStatus.AWAITING_BUYER))
        }
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, admin.error.code)

        caller(partyId = 500L) // another agent
        val other = assertFailsWith<ForbiddenException> {
            service.ensureIsOfferAgent(offer.copy(status = OfferStatus.AWAITING_BUYER))
        }
        assertEquals(ErrorCode.MANDATE_ACCESS_DENIED, other.error.code)
    }

    private fun application(application: String) {
        doReturn(application).whenever(principal).getApplication()
    }

    private fun caller(partyId: Long?) {
        doReturn(partyId).whenever(callerService).findPartyIdOrNull(principal)
        doReturn(partyId).whenever(callerService).findPartyIdOrNull()
        doReturn(false).whenever(callerService).isAdmin(principal)
    }
}

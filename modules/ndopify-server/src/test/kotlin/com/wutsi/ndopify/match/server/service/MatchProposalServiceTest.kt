package com.wutsi.ndopify.match.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.match.dto.MatchRejectionReason
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.match.dto.RejectMatchRequest
import com.wutsi.ndopify.match.server.dao.MatchRepository
import com.wutsi.ndopify.match.server.domain.MatchEntity
import com.wutsi.ndopify.match.server.event.MatchAnsweredEvent
import com.wutsi.ndopify.match.server.event.MatchResentEvent
import com.wutsi.ndopify.match.server.mail.MatchProposedMailet
import org.mockito.Mockito.verifyNoInteractions
import org.springframework.context.ApplicationEventPublisher
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.Date
import java.util.Optional
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class MatchProposalServiceTest {
    private val dao = mock<MatchRepository>()
    private val matchService = mock<MatchService>()
    private val customerService = mock<CustomerService>()
    private val agentService = mock<AgentService>()
    private val mandateDao = mock<MandateRepository>()
    private val mailet = mock<MatchProposedMailet>()
    private val notifier = mock<MatchAnsweredNotifier>()
    private val autoProposedNotifier = mock<MatchAutoProposedNotifier>()
    private val eventPublisher = mock<ApplicationEventPublisher>()
    private val clock = Clock.fixed(Instant.parse("2026-11-15T10:00:00Z"), ZoneId.of("UTC"))
    private val service = MatchProposalService(
        dao, matchService, customerService, agentService, mandateDao, mailet, notifier, autoProposedNotifier,
        eventPublisher, clock, mock(), 7L, Duration.ofMinutes(15),
    )

    private val mandate = MandateEntity(
        id = 1L,
        tenantId = 1L,
        customerId = 10L,
        agentId = 20L,
        status = MandateStatus.APPROVED,
    )
    private val listing = ListingEntity(id = 102L, title = "Small apartment", status = ListingStatus.PUBLISHED)
    private val match = MatchEntity(
        id = 2L,
        tenantId = 1L,
        mandate = mandate,
        listing = listing,
        agentId = 20L,
        status = MatchStatus.PROPOSED,
    )
    private val customer = CustomerEntity(id = 10L)
    private val agent = AgentEntity(id = 20L)

    @BeforeTest
    fun setUp() {
        doReturn(match).whenever(matchService).findById(2L)
        doAnswer { it.arguments[0] }.whenever(dao).save(any())
    }

    @Test
    fun `accept publishes the answer`() {
        service.accept(2L)

        assertEquals(MatchStatus.ACCEPTED, saved().status)
        val event = argumentCaptor<MatchAnsweredEvent>()
        verify(eventPublisher).publishEvent(event.capture())
        assertEquals(
            MatchAnsweredEvent(matchId = 2L, mandateId = 1L, tenantId = 1L, status = MatchStatus.ACCEPTED),
            event.firstValue,
        )
    }

    @Test
    fun `reject publishes the answer with its reason`() {
        service.reject(2L, RejectMatchRequest(reasonCode = MatchRejectionReason.PRICE, reason = " Trop loin. "))

        val saved = saved()
        assertEquals(MatchStatus.REJECTED, saved.status)
        assertEquals(MatchRejectionReason.PRICE, saved.rejectionReasonCode)
        assertEquals("Trop loin.", saved.rejectionReason)
        val event = argumentCaptor<MatchAnsweredEvent>()
        verify(eventPublisher).publishEvent(event.capture())
        assertEquals(
            MatchAnsweredEvent(matchId = 2L, mandateId = 1L, tenantId = 1L, status = MatchStatus.REJECTED),
            event.firstValue,
        )
    }

    @Test
    fun `an answer to a match not proposed publishes nothing`() {
        doReturn(match.copy(status = MatchStatus.ACTIVE)).whenever(matchService).findById(2L)

        assertFailsWith<ConflictException> { service.accept(2L) }

        verify(eventPublisher, never()).publishEvent(any())
    }

    @Test
    fun `answered - the search agent is notified`() {
        doReturn(Optional.of(match.copy(status = MatchStatus.ACCEPTED))).whenever(dao).findById(2L)
        doReturn(customer).whenever(customerService).findById(10L)
        doReturn(agent).whenever(agentService).findById(20L)

        service.sendAnsweredNotification(2L)

        verify(notifier).send(match.copy(status = MatchStatus.ACCEPTED), customer, agent)
    }

    @Test
    fun `answered - a co-brokerage match notifies the search agent only`() {
        val listingMandate = MandateEntity(id = 11L, tenantId = 1L, agentId = 30L)
        val coBrokerage = match.copy(
            status = MatchStatus.ACCEPTED,
            agentId = 20L,
            listing = listing.copy(mandate = listingMandate),
        )
        doReturn(Optional.of(coBrokerage)).whenever(dao).findById(2L)
        doReturn(customer).whenever(customerService).findById(10L)
        doReturn(agent).whenever(agentService).findById(20L)

        service.sendAnsweredNotification(2L)

        verify(notifier).send(coBrokerage, customer, agent)
        verify(agentService, never()).findById(30L)
    }

    @Test
    fun `answered - nothing for a proposal not answered`() {
        doReturn(Optional.of(match)).whenever(dao).findById(2L)

        service.sendAnsweredNotification(2L)

        verifyNoInteractions(notifier)
    }

    @Test
    fun `answered - nothing for an unknown match`() {
        doReturn(Optional.empty<MatchEntity>()).whenever(dao).findById(999L)

        service.sendAnsweredNotification(999L)

        verifyNoInteractions(notifier)
    }

    @Test
    fun `resend a proposed match restarts its window`() {
        service.resend(2L)

        val saved = saved()
        assertEquals(MatchStatus.PROPOSED, saved.status)
        assertEquals(Date.from(clock.instant()), saved.proposedAt)
        assertEquals(Date.from(clock.instant()), saved.resentAt)
        val event = argumentCaptor<MatchResentEvent>()
        verify(eventPublisher).publishEvent(event.capture())
        assertEquals(MatchResentEvent(matchId = 2L, tenantId = 1L), event.firstValue)
    }

    @Test
    fun `resend an accepted match keeps its answer`() {
        val answeredAt = Date.from(clock.instant().minusSeconds(3600))
        doReturn(match.copy(status = MatchStatus.ACCEPTED, answeredAt = answeredAt)).whenever(matchService).findById(2L)

        service.resend(2L)

        val saved = saved()
        assertEquals(MatchStatus.ACCEPTED, saved.status)
        assertEquals(answeredAt, saved.answeredAt)
        assertNull(saved.proposedAt)
        assertEquals(Date.from(clock.instant()), saved.resentAt)
    }

    @Test
    fun `resend too soon`() {
        doReturn(match.copy(resentAt = Date.from(clock.instant().minusSeconds(60)))).whenever(matchService).findById(2L)

        assertFailsWith<ConflictException> { service.resend(2L) }
        verify(dao, never()).save(any())
        verify(eventPublisher, never()).publishEvent(any())
    }

    @Test
    fun `resend a match not proposed nor accepted`() {
        doReturn(match.copy(status = MatchStatus.ACTIVE)).whenever(matchService).findById(2L)

        assertFailsWith<ConflictException> { service.resend(2L) }
        verify(eventPublisher, never()).publishEvent(any())
    }

    @Test
    fun `resend a proposed match of a closed search`() {
        doReturn(match.copy(mandate = mandate.copy(status = MandateStatus.CLOSED))).whenever(matchService).findById(2L)

        assertFailsWith<ConflictException> { service.resend(2L) }
    }

    @Test
    fun `resend a proposed match whose listing is gone`() {
        doReturn(match.copy(listing = listing.copy(status = ListingStatus.RENTED))).whenever(matchService).findById(2L)

        assertFailsWith<ConflictException> { service.resend(2L) }
    }

    @Test
    fun `resent - the customer is e-mailed for proposed and accepted`() {
        doReturn(Optional.of(match)).whenever(dao).findById(2L)
        doReturn(customer).whenever(customerService).findById(10L)
        doReturn(agent).whenever(agentService).findById(20L)
        service.sendResentEmail(2L)
        verify(mailet).send(listOf(match), customer, agent)

        val accepted = match.copy(status = MatchStatus.ACCEPTED)
        doReturn(Optional.of(accepted)).whenever(dao).findById(2L)
        service.sendResentEmail(2L)
        verify(mailet).send(listOf(accepted), customer, agent)
    }

    @Test
    fun `resent - nothing for another status`() {
        doReturn(Optional.of(match.copy(status = MatchStatus.REJECTED))).whenever(dao).findById(2L)

        service.sendResentEmail(2L)

        verifyNoInteractions(mailet)
    }

    @Test
    fun `sendAcceptedEmail e-mails the customer an accepted match`() {
        val accepted = match.copy(status = MatchStatus.ACCEPTED)
        doReturn(Optional.of(accepted)).whenever(dao).findById(2L)
        doReturn(customer).whenever(customerService).findById(10L)
        doReturn(agent).whenever(agentService).findById(20L)

        service.sendAcceptedEmail(2L)

        verify(mailet).send(listOf(accepted), customer, agent)
    }

    @Test
    fun `sendAcceptedEmail ignores a match that isn't accepted`() {
        doReturn(Optional.of(match)).whenever(dao).findById(2L) // PROPOSED

        service.sendAcceptedEmail(2L)

        verifyNoInteractions(mailet)
    }

    @Test
    fun `sendAcceptedEmail ignores an unknown match`() {
        doReturn(Optional.empty<MatchEntity>()).whenever(dao).findById(99L)

        service.sendAcceptedEmail(99L)

        verifyNoInteractions(mailet)
    }

    @Test
    fun `auto-proposed - the agent hears about the proposed matches, best rank first`() {
        val best = match.copy(rankingScore = 0.9)
        val lower = match.copy(id = 3L, rankingScore = 0.5)
        doReturn(listOf(lower, best)).whenever(dao).findAllById(listOf(2L, 3L))
        doReturn(customer).whenever(customerService).findById(10L)
        doReturn(agent).whenever(agentService).findById(20L)

        service.sendAutoProposedNotification(listOf(2L, 3L))

        verify(autoProposedNotifier).send(listOf(best, lower), customer, agent)
    }

    @Test
    fun `auto-proposed - nothing once the matches are no longer proposed`() {
        doReturn(listOf(match.copy(status = MatchStatus.ACCEPTED))).whenever(dao).findAllById(listOf(2L))

        service.sendAutoProposedNotification(listOf(2L))

        verifyNoInteractions(autoProposedNotifier)
    }

    @Test
    fun `propose never notifies the agent on its own`() {
        doReturn(match.copy(status = MatchStatus.ACTIVE)).whenever(matchService).findById(2L)

        service.propose(listOf(2L))

        verifyNoInteractions(autoProposedNotifier)
    }

    private fun saved(): MatchEntity {
        val saved = argumentCaptor<MatchEntity>()
        verify(dao).save(saved.capture())
        return saved.firstValue
    }
}

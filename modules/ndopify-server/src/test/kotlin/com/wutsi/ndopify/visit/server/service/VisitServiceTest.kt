package com.wutsi.ndopify.visit.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argThat
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.atLeastOnce
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.listing.server.service.ListingService
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.match.server.dao.MatchRepository
import com.wutsi.ndopify.match.server.domain.MatchEntity
import com.wutsi.ndopify.party.server.domain.PartyEntity
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantService
import com.wutsi.ndopify.visit.dto.CreateMatchVisitRequest
import com.wutsi.ndopify.visit.dto.ScheduleVisitRequest
import com.wutsi.ndopify.visit.dto.VisitFeedbackRequest
import com.wutsi.ndopify.visit.dto.VisitInterest
import com.wutsi.ndopify.visit.dto.VisitNoShowReason
import com.wutsi.ndopify.visit.dto.VisitParty
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.dto.VisitType
import com.wutsi.ndopify.visit.server.dao.VisitRepository
import com.wutsi.ndopify.visit.server.domain.VisitEntity
import com.wutsi.ndopify.visit.server.domain.VisitStatuses
import com.wutsi.ndopify.visit.server.event.VisitCancelledEvent
import com.wutsi.ndopify.visit.server.event.VisitConfirmedEvent
import com.wutsi.ndopify.visit.server.event.VisitFeedbackSentEvent
import com.wutsi.ndopify.visit.server.event.VisitRequestedEvent
import org.springframework.context.ApplicationEventPublisher
import org.springframework.orm.ObjectOptimisticLockingFailureException
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionStatus
import org.springframework.transaction.support.TransactionTemplate
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date
import java.util.Optional
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class VisitServiceTest {
    private val dao = mock<VisitRepository>()
    private val matchDao = mock<MatchRepository>()
    private val customerService = mock<CustomerService>()
    private val listingService = mock<ListingService>()
    private val tenantService = mock<TenantService>()
    private val codeGenerator = mock<VisitCodeGenerator>()
    private val transactionManager = mock<PlatformTransactionManager>()
    private val tx = TransactionTemplate(transactionManager)
    private val eventPublisher = mock<ApplicationEventPublisher>()

    // 2026-12-01 10:00 in Douala
    private val clock = Clock.fixed(Instant.parse("2026-12-01T09:00:00Z"), ZoneId.of("UTC"))

    private val service = VisitService(
        dao,
        matchDao,
        customerService,
        listingService,
        tenantService,
        codeGenerator,
        eventPublisher,
        tx,
        clock,
        VisitPolicyProperties(),
    )

    private val tenant = TenantEntity(id = 1L, timeZone = "Africa/Douala")
    private val visit = VisitEntity(
        id = 1L,
        tenantId = 1L,
        matchId = 1L,
        mandateId = 1L,
        listingId = 101L,
        agentId = 20L,
        customerId = 10L,
        status = VisitStatus.REQUESTED,
        type = VisitType.ON_SITE,
    )

    @BeforeTest
    fun setUp() {
        doReturn(visit).whenever(dao).findByIdForUpdate(1L)
        doReturn(Optional.of(visit)).whenever(dao).findById(1L)
        doReturn(tenant).whenever(tenantService).findById(1L)
        doReturn("1234").whenever(codeGenerator).generate()
        doAnswer { it.arguments[0] }.whenever(dao).save(any())
        doReturn(mock<TransactionStatus>()).whenever(transactionManager).getTransaction(any())
    }

    @Test
    fun `confirmed less than 24h ahead marks the reminder as sent`() {
        service.schedule(1L, ScheduleVisitRequest(scheduledAt = date(2026, 12, 2, 8, 0)))

        val saved = saved()
        assertEquals(VisitStatus.CONFIRMED, saved.status)
        assertEquals("1234", saved.code)
        assertEquals(Date(clock.millis()), saved.reminderSentAt)
    }

    @Test
    fun `confirmed 24h ahead or more leaves the reminder unsent`() {
        service.schedule(1L, ScheduleVisitRequest(scheduledAt = date(2026, 12, 2, 10, 0)))

        assertNull(saved().reminderSentAt)
    }

    // The agent books a visit for an accepted match (POST /v1/matches/{id}/visits)

    private val acceptedMatch = MatchEntity(
        id = 1L,
        tenantId = 1L,
        mandate = MandateEntity(id = 1L, customerId = 10L, agentId = 20L, status = MandateStatus.APPROVED),
        listing = ListingEntity(id = 101L, status = ListingStatus.PUBLISHED),
        agentId = 20L,
        status = MatchStatus.ACCEPTED,
    )

    private fun givenBookable(match: MatchEntity = acceptedMatch) {
        doReturn(match).whenever(matchDao).findByIdForUpdate(1L)
        doReturn(false).whenever(dao).existsByMatchIdAndStatusIn(1L, VisitStatuses.OPEN)
        // The saved row gets its generated id: the confirmation event carries it
        doAnswer { (it.arguments[0] as VisitEntity).copy(id = 1L) }.whenever(dao).save(any())
    }

    @Test
    fun `booked - CONFIRMED, created by the agent, and only the confirmation is published`() {
        givenBookable()

        service.createForAgent(1L, CreateMatchVisitRequest(VisitType.ON_SITE, date(2026, 12, 2, 10, 0)))

        val saved = saved()
        assertEquals(VisitStatus.CONFIRMED, saved.status)
        assertEquals(VisitParty.AGENT, saved.createdBy)
        assertEquals(1L, saved.matchId)
        assertEquals(1L, saved.mandateId)
        assertEquals(101L, saved.listingId)
        assertEquals(20L, saved.agentId)
        assertEquals(10L, saved.customerId)
        assertEquals(VisitType.ON_SITE, saved.type)
        assertEquals(date(2026, 12, 2, 10, 0), saved.scheduledAt)
        assertEquals("1234", saved.code)
        assertEquals(0, saved.codeAttempts)
        assertNull(saved.reminderSentAt) // more than 24 h ahead
        verify(eventPublisher).publishEvent(VisitConfirmedEvent(visitId = 1L, tenantId = 1L))
        verify(eventPublisher, never()).publishEvent(any<VisitRequestedEvent>())
    }

    @Test
    fun `booked less than 24h ahead is its own reminder`() {
        givenBookable()

        service.createForAgent(1L, CreateMatchVisitRequest(VisitType.ON_SITE, date(2026, 12, 2, 8, 0)))

        assertEquals(Date(clock.millis()), saved().reminderSentAt)
    }

    @Test
    fun `booked - the type, then the slot, are checked before the match's state`() {
        givenBookable(acceptedMatch.copy(status = MatchStatus.PROPOSED))

        // UNKNOWN type, today: the type is reported, not the slot
        assertEquals(ErrorCode.HTTP_INVALID_PARAMETER, assertFailsWith<BadRequestException> {
            service.createForAgent(1L, CreateMatchVisitRequest(VisitType.UNKNOWN, date(2026, 12, 1, 10, 0)))
        }.error.code)
        // A valid type, today: the slot is reported, not the match's status
        assertEquals(ErrorCode.VISIT_INVALID_SLOT, assertFailsWith<BadRequestException> {
            service.createForAgent(1L, CreateMatchVisitRequest(VisitType.ON_SITE, date(2026, 12, 1, 10, 0)))
        }.error.code)
        // A valid slot: the match's status
        assertEquals(ErrorCode.MATCH_NOT_ACCEPTED, assertFailsWith<ConflictException> {
            service.createForAgent(1L, CreateMatchVisitRequest(VisitType.ON_SITE, date(2026, 12, 2, 10, 0)))
        }.error.code)
        verify(dao, never()).save(any())
    }

    @Test
    fun `booked - an ended mandate or an unpublished listing is refused`() {
        givenBookable(acceptedMatch.copy(mandate = acceptedMatch.mandate.copy(status = MandateStatus.CLOSED)))
        assertEquals(ErrorCode.MANDATE_NOT_APPROVED, assertFailsWith<ConflictException> {
            service.createForAgent(1L, CreateMatchVisitRequest(VisitType.ON_SITE, date(2026, 12, 2, 10, 0)))
        }.error.code)

        givenBookable(acceptedMatch.copy(listing = ListingEntity(id = 101L, status = ListingStatus.DRAFT)))
        assertEquals(ErrorCode.LISTING_NOT_PUBLISHED, assertFailsWith<ConflictException> {
            service.createForAgent(1L, CreateMatchVisitRequest(VisitType.ON_SITE, date(2026, 12, 2, 10, 0)))
        }.error.code)
        verify(dao, never()).save(any())
    }

    @Test
    fun `booked - an unknown match`() {
        doReturn(null).whenever(matchDao).findByIdForUpdate(999L)

        assertEquals(ErrorCode.MATCH_NOT_FOUND, assertFailsWith<NotFoundException> {
            service.createForAgent(999L, CreateMatchVisitRequest(VisitType.ON_SITE, date(2026, 12, 2, 10, 0)))
        }.error.code)
    }

    @Test
    fun `booked - an open visit already exists`() {
        givenBookable()
        doReturn(true).whenever(dao).existsByMatchIdAndStatusIn(1L, VisitStatuses.OPEN)

        assertEquals(ErrorCode.VISIT_ALREADY_EXISTS, assertFailsWith<ConflictException> {
            service.createForAgent(1L, CreateMatchVisitRequest(VisitType.ON_SITE, date(2026, 12, 2, 10, 0)))
        }.error.code)
        verify(dao, never()).save(any())
    }

    @Test
    fun `feedback publishes the notification event`() {
        doReturn(visit.copy(status = VisitStatus.COMPLETED)).whenever(dao).findByIdForUpdate(1L)

        service.feedback(1L, VisitFeedbackRequest(interest = VisitInterest.INTERESTED))

        verify(eventPublisher).publishEvent(VisitFeedbackSentEvent(visitId = 1L, tenantId = 1L))
    }

    @Test
    fun `expire the requests at least 48h old whose slot passed`() {
        val other = visit.copy(id = 2L)
        doReturn(listOf(visit, other)).whenever(dao).findByStatusAndCreatedAtBeforeAndRequestedAtBefore(
            eq(VisitStatus.REQUESTED),
            eq(Date.from(Instant.parse("2026-11-29T09:00:00Z"))),
            eq(Date.from(Instant.parse("2026-12-01T09:00:00Z"))),
        )

        assertEquals(2, service.expireDue())

        assertEquals(VisitStatus.EXPIRED, saved().status)
    }

    @Test
    fun `a visit changed meanwhile is skipped when expiring`() {
        val other = visit.copy(id = 2L)
        doReturn(listOf(visit, other)).whenever(dao).findByStatusAndCreatedAtBeforeAndRequestedAtBefore(
            eq(VisitStatus.REQUESTED),
            any(),
            any(),
        )
        doThrow(ObjectOptimisticLockingFailureException(VisitEntity::class.java, 1L))
            .whenever(dao).save(argThat { id == 1L })

        assertEquals(1, service.expireDue())

        assertEquals(VisitStatus.EXPIRED, saved().status)
    }

    @Test
    fun `remind the confirmed visits starting within 24h, once`() {
        val confirmed = visit.copy(status = VisitStatus.CONFIRMED)
        doReturn(listOf(confirmed)).whenever(dao)
            .findByStatusAndScheduledAtBetweenAndReminderSentAtIsNull(eq(VisitStatus.CONFIRMED), any(), any())

        assertEquals(1, service.remindDue())

        val saved = saved()
        assertEquals(VisitStatus.CONFIRMED, saved.status)
        assertEquals(Date(clock.millis()), saved.reminderSentAt)
    }

    @Test
    fun `a missing check-in 4h later is the agent's no-show`() {
        doReturn(listOf(visit.copy(status = VisitStatus.CONFIRMED))).whenever(dao)
            .findByStatusAndScheduledAtBefore(eq(VisitStatus.CONFIRMED), any())

        assertEquals(1, service.markAgentNoShows())

        val saved = saved()
        assertEquals(VisitStatus.NO_SHOW, saved.status)
        assertEquals(VisitParty.AGENT, saved.noShowParty)
        assertEquals(VisitNoShowReason.AGENT_ABSENT, saved.noShowReason)
    }

    @Test
    fun `an ended mandate cancels the open visits the query returns`() {
        val requested = visit.copy(id = 2L, status = VisitStatus.REQUESTED, scheduledAt = null)
        val confirmed = visit.copy(id = 1L, status = VisitStatus.CONFIRMED, scheduledAt = date(2026, 12, 2, 10, 0))
        // The repository query already excludes CHECKED_IN/COMPLETED; VisitRepositoryTest pins that exclusion.
        doReturn(listOf(requested, confirmed)).whenever(dao)
            .findOpenByMandateOrListingMandate(eq(1L), any())

        assertEquals(2, service.cancelForEndedMandate(1L))

        val saved = argumentCaptor<VisitEntity>()
        verify(dao, times(2)).save(saved.capture())
        saved.allValues.forEach {
            assertEquals(VisitStatus.CANCELLED, it.status)
            assertEquals(VisitParty.SYSTEM, it.cancelledBy)
            assertNotNull(it.cancelledAt)
            assertNull(it.cancellationReason)
        }
        verify(eventPublisher, times(2)).publishEvent(any<VisitCancelledEvent>())
    }

    @Test
    fun `the catch-up sweep cancels the open visits of ended mandates`() {
        val requested = visit.copy(id = 3L, status = VisitStatus.REQUESTED, scheduledAt = null)
        val confirmed = visit.copy(id = 1L, status = VisitStatus.CONFIRMED, scheduledAt = date(2026, 12, 2, 10, 0))
        doReturn(listOf(requested, confirmed)).whenever(dao)
            .findOpenByEndedMandate(any(), any(), any())

        assertEquals(2, service.cancelEndedMandateVisits(100))

        val saved = argumentCaptor<VisitEntity>()
        verify(dao, times(2)).save(saved.capture())
        saved.allValues.forEach {
            assertEquals(VisitStatus.CANCELLED, it.status)
            assertEquals(VisitParty.SYSTEM, it.cancelledBy)
            assertNotNull(it.cancelledAt)
            assertNull(it.cancellationReason)
        }
        verify(eventPublisher, times(2)).publishEvent(any<VisitCancelledEvent>())
    }

    @Test
    fun `the co-brokerage read covers the agent's live listings`() {
        val agent = AgentEntity(id = 20L, party = PartyEntity(id = 200L))
        doReturn(listOf(visit)).whenever(dao).findCoBrokerageByListingAgent(eq(20L), any(), any())

        assertEquals(listOf(visit), service.findCoBrokerageForAgent(agent))

        verify(dao).findCoBrokerageByListingAgent(
            20L,
            setOf(VisitStatus.CONFIRMED, VisitStatus.CHECKED_IN),
            setOf(ListingStatus.PUBLISHED, ListingStatus.RENTED, ListingStatus.SOLD),
        )
    }

    private fun saved(): VisitEntity {
        val captor = argumentCaptor<VisitEntity>()
        verify(dao, atLeastOnce()).save(captor.capture())
        return captor.lastValue
    }

    private fun date(year: Int, month: Int, day: Int, hour: Int, minute: Int): Date =
        Date.from(
            LocalDateTime.of(year, month, day, hour, minute)
                .atZone(ZoneId.of("Africa/Douala"))
                .toInstant(),
        )
}

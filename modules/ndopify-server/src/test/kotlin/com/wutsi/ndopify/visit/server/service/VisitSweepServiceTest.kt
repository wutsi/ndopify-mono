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
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.visit.dto.VisitNoShowReason
import com.wutsi.ndopify.visit.dto.VisitParty
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.dto.VisitType
import com.wutsi.ndopify.visit.server.dao.VisitRepository
import com.wutsi.ndopify.visit.server.domain.VisitEntity
import com.wutsi.ndopify.visit.server.event.VisitCancelledEvent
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
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class VisitSweepServiceTest {
    private val dao = mock<VisitRepository>()
    private val transactionManager = mock<PlatformTransactionManager>()
    private val tx = TransactionTemplate(transactionManager)
    private val eventPublisher = mock<ApplicationEventPublisher>()

    // 2026-12-01 10:00 in Douala
    private val clock = Clock.fixed(Instant.parse("2026-12-01T09:00:00Z"), ZoneId.of("UTC"))

    private val service = VisitSweepService(
        dao,
        eventPublisher,
        tx,
        clock,
        VisitPolicyProperties(),
    )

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
        doAnswer { it.arguments[0] }.whenever(dao).save(any())
        doReturn(mock<TransactionStatus>()).whenever(transactionManager).getTransaction(any())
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

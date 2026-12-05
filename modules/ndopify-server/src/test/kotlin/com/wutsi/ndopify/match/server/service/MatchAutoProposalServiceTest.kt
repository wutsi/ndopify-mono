package com.wutsi.ndopify.match.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.anyOrNull
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.match.server.dao.MatchRepository
import com.wutsi.ndopify.match.server.domain.MatchEntity
import com.wutsi.ndopify.match.server.event.MatchesAutoProposedEvent
import org.mockito.Mockito.verifyNoInteractions
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.PageRequest
import org.springframework.orm.ObjectOptimisticLockingFailureException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals

class MatchAutoProposalServiceTest {
    private val dao = mock<MatchRepository>()
    private val proposalService = mock<MatchProposalService>()
    private val eventPublisher = mock<ApplicationEventPublisher>()
    private val clock = Clock.fixed(Instant.parse("2026-11-14T12:00:00Z"), ZoneOffset.UTC)
    private val service = MatchAutoProposalService(
        dao = dao,
        proposalService = proposalService,
        clock = clock,
        afterHours = 0,
        batchSize = 100,
        eventPublisher = eventPublisher,
    )

    @Test
    fun `proposes every own match on the next run, best score first`() {
        doReturn(
            listOf(
                match(id = 11, mandateId = 1, score = 0.5),
                match(id = 10, mandateId = 1, score = 0.9),
                match(id = 21, mandateId = 2, score = 0.7),
            ),
        ).whenever(dao).findStalled(
            status = MatchStatus.ACTIVE,
            before = Date.from(Instant.parse("2026-11-14T12:00:00Z")), // after-hours = 0: now, not 24 h ago
            mandateStatus = MandateStatus.APPROVED,
            listingStatus = ListingStatus.PUBLISHED,
            mandateId = null,
            listingId = null,
            page = PageRequest.of(0, 100),
        )
        doReturn(emptyList<MatchEntity>()).whenever(proposalService).propose(any())

        assertEquals(3, service.autoProposeDue())

        verify(proposalService).propose(listOf(10L, 11L))
        verify(proposalService).propose(listOf(21L))
    }

    @Test
    fun `the configured delay moves the cut-off back`() {
        val delayed = MatchAutoProposalService(
            dao = dao,
            proposalService = proposalService,
            clock = clock,
            afterHours = 24,
            batchSize = 100,
            eventPublisher = eventPublisher,
        )
        doReturn(listOf(match(id = 10, mandateId = 1, score = 0.9)))
            .whenever(dao).findStalled(
                status = MatchStatus.ACTIVE,
                before = Date.from(Instant.parse("2026-11-13T12:00:00Z")), // after-hours = 24: a day before now
                mandateStatus = MandateStatus.APPROVED,
                listingStatus = ListingStatus.PUBLISHED,
                mandateId = null,
                listingId = null,
                page = PageRequest.of(0, 100),
            )
        doReturn(emptyList<MatchEntity>()).whenever(proposalService).propose(any())

        assertEquals(1, delayed.autoProposeDue())

        verify(dao).findStalled(
            status = MatchStatus.ACTIVE,
            before = Date.from(Instant.parse("2026-11-13T12:00:00Z")),
            mandateStatus = MandateStatus.APPROVED,
            listingStatus = ListingStatus.PUBLISHED,
            mandateId = null,
            listingId = null,
            page = PageRequest.of(0, 100),
        )
        verify(proposalService).propose(listOf(10L))
    }

    @Test
    fun `keeps the best 20 per mandate`() {
        doReturn((1L..25L).map { match(id = it, mandateId = 1, score = it.toDouble()) })
            .whenever(dao).findStalled(any(), any(), any(), any(), anyOrNull(), anyOrNull(), any())
        doReturn(emptyList<MatchEntity>()).whenever(proposalService).propose(any())

        assertEquals(20, service.autoProposeDue())

        verify(proposalService).propose((25L downTo 6L).toList())
    }

    @Test
    fun `the top 20 are the best ranks, not the best scores`() {
        doReturn(
            (1L..25L).map { match(id = it, mandateId = 1, score = (26L - it).toDouble(), rankingScore = it.toDouble()) },
        ).whenever(dao).findStalled(any(), any(), any(), any(), anyOrNull(), anyOrNull(), any())
        doReturn(emptyList<MatchEntity>()).whenever(proposalService).propose(any())

        assertEquals(20, service.autoProposeDue())

        verify(proposalService).propose((25L downTo 6L).toList())
    }

    @Test
    fun `equal ranks fall back to the relevance, then the id`() {
        doReturn(
            listOf(
                match(id = 12, mandateId = 1, score = 0.7, rankingScore = 0.8),
                match(id = 11, mandateId = 1, score = 0.9, rankingScore = 0.8),
                match(id = 13, mandateId = 1, score = 0.7, rankingScore = 0.8),
            ),
        ).whenever(dao).findStalled(any(), any(), any(), any(), anyOrNull(), anyOrNull(), any())
        doReturn(emptyList<MatchEntity>()).whenever(proposalService).propose(any())

        service.autoProposeDue()

        verify(proposalService).propose(listOf(11L, 12L, 13L))
    }

    @Test
    fun `an optimistic-lock conflict skips that mandate only`() {
        doReturn(listOf(match(id = 10, mandateId = 1, score = 0.9), match(id = 20, mandateId = 2, score = 0.8)))
            .whenever(dao).findStalled(any(), any(), any(), any(), anyOrNull(), anyOrNull(), any())
        doThrow(ObjectOptimisticLockingFailureException(MatchEntity::class.java, 10L))
            .whenever(proposalService).propose(listOf(10L))
        doReturn(emptyList<MatchEntity>()).whenever(proposalService).propose(listOf(20L))

        assertEquals(1, service.autoProposeDue())

        verify(proposalService).propose(listOf(20L))
    }

    @Test
    fun `a failed proposal publishes nothing`() {
        doReturn(listOf(match(id = 10, mandateId = 1, score = 0.9)))
            .whenever(dao).findStalled(any(), any(), any(), any(), anyOrNull(), anyOrNull(), any())
        doThrow(ObjectOptimisticLockingFailureException(MatchEntity::class.java, 10L))
            .whenever(proposalService).propose(listOf(10L))

        assertEquals(0, service.autoProposeDue())

        verifyNoInteractions(eventPublisher)
    }

    @Test
    fun `publishes one auto-proposal event per mandate`() {
        doReturn(listOf(match(id = 10, mandateId = 1, score = 0.9), match(id = 20, mandateId = 2, score = 0.8)))
            .whenever(dao).findStalled(any(), any(), any(), any(), anyOrNull(), anyOrNull(), any())
        doReturn(emptyList<MatchEntity>()).whenever(proposalService).propose(any())

        service.autoProposeDue()

        val events = argumentCaptor<MatchesAutoProposedEvent>()
        verify(eventPublisher, times(2)).publishEvent(events.capture())
        assertEquals(listOf(10L), events.firstValue.matchIds)
        assertEquals(listOf(20L), events.secondValue.matchIds)
        assertEquals(listOf(1L, 1L), events.allValues.map { it.tenantId })
    }

    @Test
    fun `a rejected notification publish still counts the proposal`() {
        doReturn(listOf(match(id = 10, mandateId = 1, score = 0.9)))
            .whenever(dao).findStalled(any(), any(), any(), any(), anyOrNull(), anyOrNull(), any())
        doReturn(emptyList<MatchEntity>()).whenever(proposalService).propose(listOf(10L))
        doThrow(IllegalStateException("executor rejected"))
            .whenever(eventPublisher).publishEvent(any<MatchesAutoProposedEvent>())

        assertEquals(1, service.autoProposeDue())

        verify(proposalService).propose(listOf(10L))
    }

    @Test
    fun `autoProposeMandate proposes the mandate's due own matches, best rank first`() {
        stubDue(listOf(match(id = 11, mandateId = 1, score = 0.5), match(id = 10, mandateId = 1, score = 0.9)), mandateId = 1)
        doReturn(emptyList<MatchEntity>()).whenever(proposalService).propose(any())

        assertEquals(2, service.autoProposeMandate(1))

        verify(proposalService).propose(listOf(10L, 11L))
        val event = argumentCaptor<MatchesAutoProposedEvent>()
        verify(eventPublisher).publishEvent(event.capture())
        assertEquals(listOf(10L, 11L), event.firstValue.matchIds)
    }

    @Test
    fun `autoProposeMandate proposes nothing when no match is due`() {
        stubDue(emptyList<MatchEntity>(), mandateId = 1)

        assertEquals(0, service.autoProposeMandate(1))

        verifyNoInteractions(proposalService, eventPublisher)
    }

    @Test
    fun `autoProposeListing proposes each mandate with a due match on the listing`() {
        stubDue(listOf(match(id = 10, mandateId = 1, score = 0.9), match(id = 20, mandateId = 2, score = 0.8)), listingId = 101)
        stubDue(listOf(match(id = 10, mandateId = 1, score = 0.9), match(id = 12, mandateId = 1, score = 0.6)), mandateId = 1)
        stubDue(listOf(match(id = 20, mandateId = 2, score = 0.8)), mandateId = 2)
        doReturn(emptyList<MatchEntity>()).whenever(proposalService).propose(any())

        assertEquals(3, service.autoProposeListing(101))

        verify(proposalService).propose(listOf(10L, 12L)) // the mandate's due matches, not only the listing's
        verify(proposalService).propose(listOf(20L))
    }

    @Test
    fun `autoProposeListing - a failing mandate does not stop the others`() {
        stubDue(listOf(match(id = 10, mandateId = 1, score = 0.9), match(id = 20, mandateId = 2, score = 0.8)), listingId = 101)
        stubDue(listOf(match(id = 10, mandateId = 1, score = 0.9)), mandateId = 1)
        stubDue(listOf(match(id = 20, mandateId = 2, score = 0.8)), mandateId = 2)
        doThrow(ObjectOptimisticLockingFailureException(MatchEntity::class.java, 10L))
            .whenever(proposalService).propose(listOf(10L))
        doReturn(emptyList<MatchEntity>()).whenever(proposalService).propose(listOf(20L))

        assertEquals(1, service.autoProposeListing(101))

        val event = argumentCaptor<MatchesAutoProposedEvent>()
        verify(eventPublisher).publishEvent(event.capture()) // one event: mandate 2's only
        assertEquals(listOf(20L), event.firstValue.matchIds)
    }

    private fun stubDue(matches: List<MatchEntity>, mandateId: Long? = null, listingId: Long? = null) {
        doReturn(matches).whenever(dao).findStalled(
            status = MatchStatus.ACTIVE,
            before = Date.from(Instant.parse("2026-11-14T12:00:00Z")),
            mandateStatus = MandateStatus.APPROVED,
            listingStatus = ListingStatus.PUBLISHED,
            mandateId = mandateId,
            listingId = listingId,
            page = PageRequest.of(0, 100),
        )
    }

    private fun match(id: Long, mandateId: Long, score: Double, rankingScore: Double = score) = MatchEntity(
        id = id,
        tenantId = 1L,
        mandate = MandateEntity(id = mandateId),
        listing = ListingEntity(id = 1000 + id),
        agentId = 20,
        status = MatchStatus.ACTIVE,
        score = score,
        rankingScore = rankingScore,
        createdAt = Date.from(Instant.parse("2026-11-13T10:00:00Z")),
    )
}

package com.wutsi.ndopify.match.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.customer.server.domain.CustomerEntity
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.match.server.dao.MatchRepository
import com.wutsi.ndopify.match.server.domain.MatchEntity
import com.wutsi.ndopify.party.server.domain.PartyEntity
import org.springframework.data.domain.PageRequest
import org.springframework.orm.ObjectOptimisticLockingFailureException
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionStatus
import org.springframework.transaction.support.TransactionTemplate
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals

class MatchInterestNudgeServiceTest {
    private val dao = mock<MatchRepository>()
    private val customerService = mock<CustomerService>()
    private val agentService = mock<AgentService>()
    private val notifier = mock<MatchInterestNotifier>()
    private val clock = Clock.fixed(Instant.parse("2026-11-18T10:00:00Z"), ZoneOffset.UTC)
    private val now = Date(clock.millis())
    private val tx = TransactionTemplate(
        mock<PlatformTransactionManager> {
            on { getTransaction(any()) } doReturn mock<TransactionStatus>()
        },
    )
    private val service = MatchInterestNudgeService(dao, customerService, agentService, notifier, tx, clock, 24, 100)

    private val approvedSearch = MandateEntity(
        id = 1L,
        tenantId = 1L,
        customerId = 10L,
        agentId = 20L,
        status = MandateStatus.APPROVED,
    )
    private val publishedListing = ListingEntity(id = 101L, title = "Nice apartment", status = ListingStatus.PUBLISHED)
    private val like = MatchEntity(
        id = 1L,
        status = MatchStatus.ACCEPTED,
        interestAt = Date(now.time - 25 * HOUR_MILLIS),
        answeredAt = Date(now.time - 25 * HOUR_MILLIS),
        mandate = approvedSearch,
        listing = publishedListing,
        agentId = 20L,
    )
    private val secondLike = like.copy(
        id = 2L,
        interestAt = Date(now.time - 2 * HOUR_MILLIS),
        answeredAt = Date(now.time - 2 * HOUR_MILLIS),
        listing = publishedListing.copy(id = 102L),
    )
    private val customer = CustomerEntity(
        id = 10L,
        party = PartyEntity(id = 100L, firstName = "Ray", lastName = "Sponsible", email = "ray.sponsible@gmail.com"),
    )
    private val agent = AgentEntity(id = 20L, party = PartyEntity(id = 200L, firstName = "Kim", lastName = "Possible"))

    @Test
    fun `AC2 - nudges one search with every pending liked match in one message and marks them`() {
        givenDue(1L)
        givenFound(1L, like, secondLike)
        givenChannels()
        doReturn(true).whenever(notifier).send(listOf(like, secondLike), customer, agent)

        assertEquals(1, service.nudgeDue())

        verify(notifier).send(listOf(like, secondLike), customer, agent)
        verify(dao).save(like.copy(agentVisitNudgedAt = now, modifiedAt = now))
        verify(dao).save(secondLike.copy(agentVisitNudgedAt = now, modifiedAt = now))
    }

    @Test
    fun `AC2 - each search's likes produce their own message`() {
        val otherSearch = approvedSearch.copy(id = 2L)
        val otherLike = like.copy(id = 3L, mandate = otherSearch, listing = publishedListing.copy(id = 103L))
        givenDue(1L, 2L)
        givenFound(1L, like, secondLike)
        givenFound(2L, otherLike)
        givenChannels()
        doReturn(true).whenever(notifier).send(listOf(like, secondLike), customer, agent)
        doReturn(true).whenever(notifier).send(listOf(otherLike), customer, agent)

        assertEquals(2, service.nudgeDue())

        verify(notifier).send(listOf(like, secondLike), customer, agent)
        verify(notifier).send(listOf(otherLike), customer, agent)
        verify(dao).save(like.copy(agentVisitNudgedAt = now, modifiedAt = now))
        verify(dao).save(secondLike.copy(agentVisitNudgedAt = now, modifiedAt = now))
        verify(dao).save(otherLike.copy(agentVisitNudgedAt = now, modifiedAt = now))
    }

    @Test
    fun `AC3 - no due liked listing sends nothing`() {
        givenDue()

        assertEquals(0, service.nudgeDue())

        verify(notifier, never()).send(any(), any(), any())
        verify(dao, never()).save(any())
    }

    @Test
    fun `AC3 - a search whose liked matches are no longer eligible sends nothing`() {
        givenDue(1L)
        givenFound(1L)

        assertEquals(0, service.nudgeDue())

        verify(notifier, never()).send(any(), any(), any())
        verify(dao, never()).save(any())
    }

    @Test
    fun `AC4 - a notifier that reaches no channel still marks the search's matches`() {
        givenDue(1L)
        givenFound(1L, like, secondLike)
        givenChannels()
        doReturn(false).whenever(notifier).send(listOf(like, secondLike), customer, agent)

        assertEquals(0, service.nudgeDue())

        verify(dao).save(like.copy(agentVisitNudgedAt = now, modifiedAt = now))
        verify(dao).save(secondLike.copy(agentVisitNudgedAt = now, modifiedAt = now))
    }

    @Test
    fun `AC4 - a failed send leaves every match of the search unmarked and other searches still go out`() {
        val otherSearch = approvedSearch.copy(id = 2L)
        val otherLike = like.copy(id = 3L, mandate = otherSearch, listing = publishedListing.copy(id = 103L))
        givenDue(1L, 2L)
        givenFound(1L, like, secondLike)
        givenFound(2L, otherLike)
        givenChannels()
        doThrow(RuntimeException("SMTP down")).whenever(notifier).send(listOf(like, secondLike), customer, agent)
        doReturn(true).whenever(notifier).send(listOf(otherLike), customer, agent)

        assertEquals(1, service.nudgeDue())

        verify(notifier).send(listOf(otherLike), customer, agent)
        verify(dao).save(otherLike.copy(agentVisitNudgedAt = now, modifiedAt = now))
        verify(dao, never()).save(like.copy(agentVisitNudgedAt = now, modifiedAt = now))
        verify(dao, never()).save(secondLike.copy(agentVisitNudgedAt = now, modifiedAt = now))
    }

    @Test
    fun `AC4 - an optimistic-lock failure skips one search and processes the next`() {
        val otherSearch = approvedSearch.copy(id = 2L)
        val otherLike = like.copy(id = 3L, mandate = otherSearch, listing = publishedListing.copy(id = 103L))
        givenDue(1L, 2L)
        givenFound(1L, like)
        givenFound(2L, otherLike)
        givenChannels()
        doReturn(true).whenever(notifier).send(listOf(like), customer, agent)
        doReturn(true).whenever(notifier).send(listOf(otherLike), customer, agent)
        doThrow(ObjectOptimisticLockingFailureException(MatchEntity::class.java, 1L))
            .whenever(dao).save(like.copy(agentVisitNudgedAt = now, modifiedAt = now))

        assertEquals(1, service.nudgeDue())

        verify(notifier).send(listOf(otherLike), customer, agent)
        verify(dao).save(otherLike.copy(agentVisitNudgedAt = now, modifiedAt = now))
    }

    @Test
    fun `AC8 - the configured delay moves the due boundary`() {
        val slowService = MatchInterestNudgeService(dao, customerService, agentService, notifier, tx, clock, 48, 100)

        assertEquals(0, slowService.nudgeDue())

        verify(dao).findInterestNudgeMandateIds(
            eq(MatchStatus.ACCEPTED),
            eq(Date(now.time - 48 * HOUR_MILLIS)),
            eq(MandateStatus.APPROVED),
            eq(ListingStatus.PUBLISHED),
            eq(PageRequest.of(0, 100)),
        )
    }

    @Test
    fun `AC8 - a batch uses the configured batch size`() {
        val smallBatchService = MatchInterestNudgeService(dao, customerService, agentService, notifier, tx, clock, 24, 5)

        assertEquals(0, smallBatchService.nudgeDue())

        verify(dao).findInterestNudgeMandateIds(
            eq(MatchStatus.ACCEPTED),
            eq(Date(now.time - 24 * HOUR_MILLIS)),
            eq(MandateStatus.APPROVED),
            eq(ListingStatus.PUBLISHED),
            eq(PageRequest.of(0, 5)),
        )
    }

    private fun givenDue(vararg mandateIds: Long) {
        doReturn(mandateIds.toList()).whenever(dao).findInterestNudgeMandateIds(
            eq(MatchStatus.ACCEPTED),
            eq(Date(now.time - 24 * HOUR_MILLIS)),
            eq(MandateStatus.APPROVED),
            eq(ListingStatus.PUBLISHED),
            eq(PageRequest.of(0, 100)),
        )
    }

    private fun givenFound(mandateId: Long, vararg matches: MatchEntity) {
        doReturn(matches.toList()).whenever(dao).findInterestNudgeByMandate(
            eq(mandateId),
            eq(MatchStatus.ACCEPTED),
            eq(MandateStatus.APPROVED),
            eq(ListingStatus.PUBLISHED),
        )
    }

    private fun givenChannels() {
        doReturn(customer).whenever(customerService).findById(10L)
        doReturn(agent).whenever(agentService).findById(20L)
    }

    private companion object {
        const val HOUR_MILLIS = 60L * 60 * 1000
    }
}

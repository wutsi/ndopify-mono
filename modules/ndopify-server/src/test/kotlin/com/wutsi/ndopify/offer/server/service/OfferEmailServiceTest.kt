package com.wutsi.ndopify.offer.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doAnswer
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
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.listing.server.domain.ListingEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.domain.OfferEmailSide
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import com.wutsi.ndopify.offer.server.event.OfferEmailResentEvent
import com.wutsi.ndopify.offer.server.mail.OfferSentMailet
import com.wutsi.ndopify.offer.server.mail.OfferTransmittedMailet
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.PageRequest
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.Date
import java.util.Optional
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OfferEmailServiceTest {
    private val now = Date.from(Instant.parse("2026-12-12T10:00:00Z"))
    private val clock = Clock.fixed(now.toInstant(), ZoneOffset.UTC)
    private val deadline = Date(now.time + Duration.ofDays(7).toMillis())
    private val retryMinInterval = Duration.ofMinutes(15)

    private val dao = mock<OfferRepository>()
    private val mandateService = mock<MandateService>()
    private val customerService = mock<CustomerService>()
    private val agentService = mock<AgentService>()
    private val recordService = mock<OfferEmailRecordService>()
    private val access = mock<OfferAccessService>()
    private val sentMailet = mock<OfferSentMailet>()
    private val transmittedMailet = mock<OfferTransmittedMailet>()
    private val eventPublisher = mock<ApplicationEventPublisher>()
    private val resendMinInterval = Duration.ofMinutes(15)

    private val service = OfferEmailService(
        dao = dao,
        mandateService = mandateService,
        customerService = customerService,
        agentService = agentService,
        recordService = recordService,
        access = access,
        sentMailet = sentMailet,
        transmittedMailet = transmittedMailet,
        eventPublisher = eventPublisher,
        clock = clock,
        retryMinInterval = retryMinInterval,
        resendMinInterval = resendMinInterval,
        buyerTtlDays = 7,
        ownerTtlDays = 7,
    )

    private val buyer = CustomerEntity(id = 10L)
    private val owner = CustomerEntity(id = 12L)
    private val agent = AgentEntity(id = 20L)
    private val listingAgent = AgentEntity(id = 30L)
    private val buyerMandate = MandateEntity(id = 1L, customerId = 10L, agentId = 20L)
    private val listingMandate = MandateEntity(id = 20L, customerId = 12L, agentId = 30L)
    private val offer = OfferEntity(
        id = 5001L,
        tenantId = 1L,
        mandate = buyerMandate,
        listing = ListingEntity(id = 107L, mandate = listingMandate, agent = listingAgent),
        status = OfferStatus.AWAITING_BUYER,
        deadline = Date(now.time + Duration.ofDays(3).toMillis()),
    )
    private val ownerOffer = offer.copy(
        status = OfferStatus.WITH_OWNER,
        ownerDeadline = Date(now.time + Duration.ofDays(3).toMillis()),
    )

    private fun stubBuyerDelivery(offer: OfferEntity = this.offer) {
        doReturn(Optional.of(offer)).whenever(dao).findById(offer.id!!)
        doReturn(agent).whenever(agentService).findByIdOrNull(20L)
        doReturn(buyer).whenever(customerService).findById(10L)
    }

    private fun stubOwnerDelivery(offer: OfferEntity = ownerOffer) {
        doReturn(Optional.of(offer)).whenever(dao).findById(offer.id!!)
        doReturn(listingMandate).whenever(mandateService).findById(20L)
        doReturn(owner).whenever(customerService).findById(12L)
        doReturn(true).whenever(transmittedMailet).send(offer, listingMandate, owner, listingAgent)
    }

    @Test
    fun `send claims and e-mails the buyer of an offer awaiting him`() {
        doReturn(true).whenever(recordService).claim(5001L, OfferEmailSide.BUYER, retryMinInterval, now)
        stubBuyerDelivery()

        assertTrue(service.send(5001L, OfferEmailSide.BUYER))

        verify(sentMailet).send(offer.copy(deadline = deadline), buyer, agent)
        verify(recordService).recordSent(5001L, OfferEmailSide.BUYER, now, deadline)
    }

    @Test
    fun `send sends nothing when the claim is refused`() {
        doReturn(false).whenever(recordService).claim(5001L, OfferEmailSide.BUYER, retryMinInterval, now)

        assertFalse(service.send(5001L, OfferEmailSide.BUYER))

        verify(dao, never()).findById(5001L)
        verify(sentMailet, never()).send(any(), any(), any())
        verify(recordService, never()).recordSent(any(), any(), any(), any())
    }

    @Test
    fun `send claims and e-mails the owner of an offer awaiting him`() {
        doReturn(true).whenever(recordService).claim(5001L, OfferEmailSide.OWNER, retryMinInterval, now)
        stubOwnerDelivery()

        assertTrue(service.send(5001L, OfferEmailSide.OWNER))

        verify(transmittedMailet).send(ownerOffer, listingMandate, owner, listingAgent)
        verify(recordService).recordSent(5001L, OfferEmailSide.OWNER, now, deadline)
    }

    @Test
    fun `a failed send is logged and records no sent time`() {
        doReturn(true).whenever(recordService).claim(5001L, OfferEmailSide.BUYER, retryMinInterval, now)
        stubBuyerDelivery()
        doThrow(IllegalStateException("smtp down"))
            .whenever(sentMailet).send(offer.copy(deadline = deadline), buyer, agent)

        assertFalse(service.send(5001L, OfferEmailSide.BUYER))

        verify(recordService, never()).recordSent(any(), any(), any(), any())
    }

    @Test
    fun `the owner's mailet declining records no sent time`() {
        doReturn(true).whenever(recordService).claim(5001L, OfferEmailSide.OWNER, retryMinInterval, now)
        stubOwnerDelivery()
        doReturn(false).whenever(transmittedMailet).send(ownerOffer, listingMandate, owner, listingAgent)

        assertFalse(service.send(5001L, OfferEmailSide.OWNER))

        verify(recordService, never()).recordSent(any(), any(), any(), any())
    }

    @Test
    fun `a mandate without agent sends nothing to the buyer`() {
        val noAgent = offer.copy(mandate = buyerMandate.copy(agentId = null))
        doReturn(true).whenever(recordService).claim(5001L, OfferEmailSide.BUYER, retryMinInterval, now)
        doReturn(Optional.of(noAgent)).whenever(dao).findById(5001L)

        assertFalse(service.send(5001L, OfferEmailSide.BUYER))

        verify(agentService, never()).findByIdOrNull(any())
        verify(sentMailet, never()).send(any(), any(), any())
        verify(recordService, never()).recordSent(any(), any(), any(), any())
    }

    @Test
    fun `deliver sends and records an already claimed attempt`() {
        stubBuyerDelivery()

        assertTrue(service.deliver(5001L, OfferEmailSide.BUYER))

        verify(recordService, never()).claim(any(), any(), any(), any())
        verify(sentMailet).send(offer.copy(deadline = deadline), buyer, agent)
        verify(recordService).recordSent(5001L, OfferEmailSide.BUYER, now, deadline)
    }

    @Test
    fun `deliver shows the stored deadline on a later resend`() {
        val stored = Date(now.time + Duration.ofDays(3).toMillis())
        val resent = offer.copy(
            deadline = stored,
            buyerEmailSentAt = Date(now.time - Duration.ofDays(1).toMillis()),
        )
        stubBuyerDelivery(offer = resent)

        assertTrue(service.deliver(5001L, OfferEmailSide.BUYER))

        verify(sentMailet).send(resent, buyer, agent)
        verify(recordService).recordSent(5001L, OfferEmailSide.BUYER, now, deadline)
    }

    @Test
    fun `deliver sends nothing when the offer no longer awaits that customer`() {
        doReturn(Optional.of(offer.copy(status = OfferStatus.WITHDRAWN))).whenever(dao).findById(5001L)

        assertFalse(service.deliver(5001L, OfferEmailSide.BUYER))

        verify(sentMailet, never()).send(any(), any(), any())
        verify(recordService, never()).recordSent(any(), any(), any(), any())
    }

    @Test
    fun `deliver an unknown offer sends nothing`() {
        doReturn(Optional.empty<OfferEntity>()).whenever(dao).findById(99L)

        assertFalse(service.deliver(99L, OfferEmailSide.BUYER))

        verify(sentMailet, never()).send(any(), any(), any())
        verify(recordService, never()).recordSent(any(), any(), any(), any())
    }

    @Test
    fun `resendEmail claims the buyer's attempt and publishes the event`() {
        doReturn(offer).whenever(dao).findByIdForUpdate(5001L)
        doAnswer { it.arguments[0] }.whenever(dao).save(any())

        service.resendEmail(5001L)

        verify(access).ensureIsSearchAgent(offer)
        val saved = argumentCaptor<OfferEntity>()
        verify(dao).save(saved.capture())
        assertEquals(now, saved.firstValue.buyerEmailAttemptAt)
        assertNull(saved.firstValue.ownerEmailAttemptAt)
        verify(eventPublisher).publishEvent(
            OfferEmailResentEvent(offerId = 5001L, tenantId = 1L, side = OfferEmailSide.BUYER),
        )
    }

    @Test
    fun `resendEmail claims the owner's side while the offer awaits the owner`() {
        doReturn(ownerOffer).whenever(dao).findByIdForUpdate(5001L)
        doAnswer { it.arguments[0] }.whenever(dao).save(any())

        service.resendEmail(5001L)

        verify(access).ensureIsListingAgent(ownerOffer)
        val saved = argumentCaptor<OfferEntity>()
        verify(dao).save(saved.capture())
        assertEquals(now, saved.firstValue.ownerEmailAttemptAt)
        assertNull(saved.firstValue.buyerEmailAttemptAt)
        verify(eventPublisher).publishEvent(
            OfferEmailResentEvent(offerId = 5001L, tenantId = 1L, side = OfferEmailSide.OWNER),
        )
    }

    @Test
    fun `resendEmail refuses an offer that awaits no answer`() {
        val draft = offer.copy(status = OfferStatus.DRAFT)
        doReturn(draft).whenever(dao).findByIdForUpdate(5001L)

        val ex = assertFailsWith<ConflictException> { service.resendEmail(5001L) }

        assertEquals(ErrorCode.OFFER_NOT_AWAITING_ANSWER, ex.error.code)
        verify(access).ensureIsOfferAgent(draft)
        verify(dao, never()).save(any())
        verify(eventPublisher, never()).publishEvent(any<Any>())
    }

    @Test
    fun `resendEmail refuses a late offer`() {
        val late = offer.copy(deadline = Date(now.time - 1000))
        doReturn(late).whenever(dao).findByIdForUpdate(5001L)

        val ex = assertFailsWith<ConflictException> { service.resendEmail(5001L) }

        assertEquals(ErrorCode.OFFER_EXPIRED, ex.error.code)
        verify(dao, never()).save(any())
        verify(eventPublisher, never()).publishEvent(any<Any>())
    }

    @Test
    fun `resendEmail refuses a send inside the minimum interval`() {
        val recent = offer.copy(buyerEmailAttemptAt = Date(now.time - Duration.ofMinutes(1).toMillis()))
        doReturn(recent).whenever(dao).findByIdForUpdate(5001L)

        val ex = assertFailsWith<ConflictException> { service.resendEmail(5001L) }

        assertEquals(ErrorCode.OFFER_RATE_LIMITED, ex.error.code)
        verify(dao, never()).save(any())
        verify(eventPublisher, never()).publishEvent(any<Any>())
    }

    @Test
    fun `resendEmail throttles the owner on the owner's recent attempt`() {
        val recent = ownerOffer.copy(ownerEmailAttemptAt = Date(now.time - Duration.ofMinutes(1).toMillis()))
        doReturn(recent).whenever(dao).findByIdForUpdate(5001L)

        val ex = assertFailsWith<ConflictException> { service.resendEmail(5001L) }

        assertEquals(ErrorCode.OFFER_RATE_LIMITED, ex.error.code)
        verify(dao, never()).save(any())
        verify(eventPublisher, never()).publishEvent(any<Any>())
    }

    @Test
    fun `resendEmail allows the owner while the buyer's attempt is recent`() {
        val buyerAttempt = Date(now.time - Duration.ofMinutes(1).toMillis())
        val recentBuyer = ownerOffer.copy(buyerEmailAttemptAt = buyerAttempt)
        doReturn(recentBuyer).whenever(dao).findByIdForUpdate(5001L)
        doAnswer { it.arguments[0] }.whenever(dao).save(any())

        service.resendEmail(5001L)

        val saved = argumentCaptor<OfferEntity>()
        verify(dao).save(saved.capture())
        assertEquals(now, saved.firstValue.ownerEmailAttemptAt)
        assertEquals(buyerAttempt, saved.firstValue.buyerEmailAttemptAt)
        verify(eventPublisher).publishEvent(
            OfferEmailResentEvent(offerId = 5001L, tenantId = 1L, side = OfferEmailSide.OWNER),
        )
    }

    @Test
    fun `resendEmail allows a send after the minimum interval`() {
        val older = offer.copy(buyerEmailAttemptAt = Date(now.time - Duration.ofMinutes(16).toMillis()))
        doReturn(older).whenever(dao).findByIdForUpdate(5001L)
        doAnswer { it.arguments[0] }.whenever(dao).save(any())

        service.resendEmail(5001L)

        val saved = argumentCaptor<OfferEntity>()
        verify(dao).save(saved.capture())
        assertEquals(now, saved.firstValue.buyerEmailAttemptAt)
        verify(eventPublisher).publishEvent(
            OfferEmailResentEvent(offerId = 5001L, tenantId = 1L, side = OfferEmailSide.BUYER),
        )
    }

    @Test
    fun `resendEmail refuses an unknown offer`() {
        doReturn(null).whenever(dao).findByIdForUpdate(99L)

        val ex = assertFailsWith<NotFoundException> { service.resendEmail(99L) }

        assertEquals(ErrorCode.OFFER_NOT_FOUND, ex.error.code)
        verify(dao, never()).save(any())
        verify(eventPublisher, never()).publishEvent(any<Any>())
    }

    @Test
    fun `retryFailed attempts each side's waiting offers and counts the e-mails that left`() {
        val before = Date(now.time - retryMinInterval.toMillis())
        val page = PageRequest.of(0, OfferEmailService.BATCH_SIZE)
        doReturn(listOf(5001L)).whenever(dao)
            .findIdsAwaitingBuyerEmailRetry(OfferStatus.AWAITING_BUYER, now, before, page)
        doReturn(listOf(5002L)).whenever(dao)
            .findIdsAwaitingOwnerEmailRetry(OfferStatus.WITH_OWNER, now, before, page)
        doReturn(true).whenever(recordService).claim(eq(5001L), eq(OfferEmailSide.BUYER), any(), any())
        doReturn(true).whenever(recordService).claim(eq(5002L), eq(OfferEmailSide.OWNER), any(), any())
        stubBuyerDelivery()
        stubOwnerDelivery(offer = ownerOffer.copy(id = 5002L))

        assertEquals(2, service.retryFailed())

        verify(sentMailet).send(offer.copy(deadline = deadline), buyer, agent)
        verify(transmittedMailet).send(ownerOffer.copy(id = 5002L), listingMandate, owner, listingAgent)
    }

    @Test
    fun `retryFailed counts only the e-mails that left`() {
        val before = Date(now.time - retryMinInterval.toMillis())
        val page = PageRequest.of(0, OfferEmailService.BATCH_SIZE)
        doReturn(listOf(5001L)).whenever(dao)
            .findIdsAwaitingBuyerEmailRetry(OfferStatus.AWAITING_BUYER, now, before, page)
        doReturn(emptyList<Long>()).whenever(dao)
            .findIdsAwaitingOwnerEmailRetry(OfferStatus.WITH_OWNER, now, before, page)
        doReturn(false).whenever(recordService).claim(eq(5001L), eq(OfferEmailSide.BUYER), any(), any())

        assertEquals(0, service.retryFailed())
    }

    @Test
    fun `retryFailed logs a failing offer and attempts the next`() {
        val before = Date(now.time - retryMinInterval.toMillis())
        val page = PageRequest.of(0, OfferEmailService.BATCH_SIZE)
        doReturn(listOf(5001L, 5002L)).whenever(dao)
            .findIdsAwaitingBuyerEmailRetry(OfferStatus.AWAITING_BUYER, now, before, page)
        doReturn(emptyList<Long>()).whenever(dao)
            .findIdsAwaitingOwnerEmailRetry(OfferStatus.WITH_OWNER, now, before, page)
        doReturn(true).whenever(recordService).claim(eq(5001L), eq(OfferEmailSide.BUYER), any(), any())
        doReturn(true).whenever(recordService).claim(eq(5002L), eq(OfferEmailSide.BUYER), any(), any())
        val second = offer.copy(id = 5002L)
        doThrow(IllegalStateException("boom")).whenever(dao).findById(5001L)
        stubBuyerDelivery(offer = second)

        assertEquals(1, service.retryFailed())

        verify(sentMailet).send(second.copy(deadline = deadline), buyer, agent)
    }
}

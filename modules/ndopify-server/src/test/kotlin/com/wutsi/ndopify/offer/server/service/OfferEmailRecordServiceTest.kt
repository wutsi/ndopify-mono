package com.wutsi.ndopify.offer.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.domain.OfferEmailSide
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import java.time.Duration
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OfferEmailRecordServiceTest {
    private val offerDao = mock<OfferRepository>()
    private val service = OfferEmailRecordService(offerDao)

    private val at = Date(1_000_000_000_000L)
    private val deadline = Date(at.time + Duration.ofDays(7).toMillis())
    private val interval = Duration.ofMinutes(15)
    private val future = Date(at.time + Duration.ofDays(1).toMillis())
    private val oldDeadline = Date(at.time + Duration.ofDays(3).toMillis())

    private fun buyerOffer(
        status: OfferStatus = OfferStatus.AWAITING_BUYER,
        deadline: Date? = future,
        buyerEmailSentAt: Date? = null,
        buyerEmailAttemptAt: Date? = null,
    ) = OfferEntity(
        id = 5001L,
        status = status,
        deadline = deadline,
        buyerEmailSentAt = buyerEmailSentAt,
        buyerEmailAttemptAt = buyerEmailAttemptAt,
    )

    private fun ownerOffer(
        status: OfferStatus = OfferStatus.WITH_OWNER,
        ownerDeadline: Date? = future,
        ownerEmailSentAt: Date? = null,
        ownerEmailAttemptAt: Date? = null,
    ) = OfferEntity(
        id = 5001L,
        status = status,
        ownerDeadline = ownerDeadline,
        ownerEmailSentAt = ownerEmailSentAt,
        ownerEmailAttemptAt = ownerEmailAttemptAt,
    )

    @Test
    fun `claim records the buyer's first attempt`() {
        doReturn(buyerOffer()).whenever(offerDao).findByIdForUpdate(5001L)

        assertTrue(service.claim(5001L, OfferEmailSide.BUYER, interval, at))

        val saved = argumentCaptor<OfferEntity>()
        verify(offerDao).save(saved.capture())
        assertEquals(at, saved.firstValue.buyerEmailAttemptAt)
        assertEquals(null, saved.firstValue.ownerEmailAttemptAt)
    }

    @Test
    fun `claim records the owner's first attempt`() {
        doReturn(ownerOffer()).whenever(offerDao).findByIdForUpdate(5001L)

        assertTrue(service.claim(5001L, OfferEmailSide.OWNER, interval, at))

        val saved = argumentCaptor<OfferEntity>()
        verify(offerDao).save(saved.capture())
        assertEquals(at, saved.firstValue.ownerEmailAttemptAt)
        assertEquals(null, saved.firstValue.buyerEmailAttemptAt)
    }

    @Test
    fun `claim refuses a recent attempt`() {
        val recent = Date(at.time - Duration.ofMinutes(1).toMillis())
        doReturn(buyerOffer(buyerEmailAttemptAt = recent)).whenever(offerDao).findByIdForUpdate(5001L)

        assertFalse(service.claim(5001L, OfferEmailSide.BUYER, interval, at))
        verify(offerDao, never()).save(any())
    }

    @Test
    fun `claim allows an attempt older than the interval`() {
        val older = Date(at.time - Duration.ofMinutes(16).toMillis())
        doReturn(buyerOffer(buyerEmailAttemptAt = older)).whenever(offerDao).findByIdForUpdate(5001L)

        assertTrue(service.claim(5001L, OfferEmailSide.BUYER, interval, at))

        val saved = argumentCaptor<OfferEntity>()
        verify(offerDao).save(saved.capture())
        assertEquals(at, saved.firstValue.buyerEmailAttemptAt)
    }

    @Test
    fun `claim refuses once the e-mail left`() {
        doReturn(buyerOffer(buyerEmailSentAt = at)).whenever(offerDao).findByIdForUpdate(5001L)

        assertFalse(service.claim(5001L, OfferEmailSide.BUYER, interval, at))
        verify(offerDao, never()).save(any())
    }

    @Test
    fun `claim refuses an offer that no longer awaits that side`() {
        doReturn(buyerOffer(status = OfferStatus.WITHDRAWN)).whenever(offerDao).findByIdForUpdate(5001L)
        doReturn(ownerOffer(ownerDeadline = Date(at.time - 1))).whenever(offerDao).findByIdForUpdate(5002L)

        assertFalse(service.claim(5001L, OfferEmailSide.BUYER, interval, at))
        assertFalse(service.claim(5002L, OfferEmailSide.OWNER, interval, at))
        verify(offerDao, never()).save(any())
    }

    @Test
    fun `claim of an unknown offer`() {
        doReturn(null).whenever(offerDao).findByIdForUpdate(99L)

        assertFalse(service.claim(99L, OfferEmailSide.BUYER, interval, at))
        verify(offerDao, never()).save(any())
    }

    @Test
    fun `recordSent anchors the buyer's deadline on the first send`() {
        doReturn(buyerOffer(deadline = oldDeadline)).whenever(offerDao).findByIdForUpdate(5001L)

        assertTrue(service.recordSent(5001L, OfferEmailSide.BUYER, at, deadline))

        val saved = argumentCaptor<OfferEntity>()
        verify(offerDao).save(saved.capture())
        assertEquals(at, saved.firstValue.buyerEmailSentAt)
        assertEquals(deadline, saved.firstValue.deadline)
        assertEquals(null, saved.firstValue.ownerEmailSentAt)
    }

    @Test
    fun `recordSent anchors the owner's deadline on the first send`() {
        doReturn(ownerOffer(ownerDeadline = oldDeadline)).whenever(offerDao).findByIdForUpdate(5001L)

        assertTrue(service.recordSent(5001L, OfferEmailSide.OWNER, at, deadline))

        val saved = argumentCaptor<OfferEntity>()
        verify(offerDao).save(saved.capture())
        assertEquals(at, saved.firstValue.ownerEmailSentAt)
        assertEquals(deadline, saved.firstValue.ownerDeadline)
        assertEquals(null, saved.firstValue.buyerEmailSentAt)
    }

    @Test
    fun `recordSent keeps an already recorded send and its deadline`() {
        val first = Date(at.time - 86_400_000L)
        doReturn(buyerOffer(buyerEmailSentAt = first, deadline = oldDeadline)).whenever(offerDao)
            .findByIdForUpdate(5001L)

        assertFalse(service.recordSent(5001L, OfferEmailSide.BUYER, at, deadline))
        verify(offerDao, never()).save(any())
    }

    @Test
    fun `recordSent keeps the deadline of an offer no longer waiting`() {
        doReturn(buyerOffer(status = OfferStatus.WITHDRAWN, deadline = oldDeadline)).whenever(offerDao)
            .findByIdForUpdate(5001L)

        assertTrue(service.recordSent(5001L, OfferEmailSide.BUYER, at, deadline))

        val saved = argumentCaptor<OfferEntity>()
        verify(offerDao).save(saved.capture())
        assertEquals(at, saved.firstValue.buyerEmailSentAt)
        assertEquals(oldDeadline, saved.firstValue.deadline)
    }

    @Test
    fun `recordSent of an unknown offer`() {
        doReturn(null).whenever(offerDao).findByIdForUpdate(99L)

        assertFalse(service.recordSent(99L, OfferEmailSide.BUYER, at, deadline))
        verify(offerDao, never()).save(any())
    }
}

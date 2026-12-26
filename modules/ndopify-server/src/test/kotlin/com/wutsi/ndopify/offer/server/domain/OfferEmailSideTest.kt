package com.wutsi.ndopify.offer.server.domain

import com.wutsi.ndopify.offer.dto.OfferStatus
import java.time.Instant
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Whether an offer still waits for each side's customer before the deadline: its e-mail is worth sending (#920). */
class OfferEmailSideTest {
    private val now: Date = Date.from(Instant.parse("2026-12-15T12:00:00Z"))
    private val future = Date(now.time + 86_400_000L)
    private val past = Date(now.time - 86_400_000L)

    @Test
    fun `the buyer is awaited before his deadline`() {
        assertTrue(OfferEntity(status = OfferStatus.AWAITING_BUYER, deadline = future).awaits(OfferEmailSide.BUYER, now))
        assertFalse(OfferEntity(status = OfferStatus.AWAITING_BUYER, deadline = past).awaits(OfferEmailSide.BUYER, now))
        assertFalse(OfferEntity(status = OfferStatus.DRAFT, deadline = future).awaits(OfferEmailSide.BUYER, now))
        assertFalse(OfferEntity(status = OfferStatus.WITHDRAWN, deadline = future).awaits(OfferEmailSide.BUYER, now))
    }

    @Test
    fun `the owner is awaited before his deadline`() {
        assertTrue(
            OfferEntity(status = OfferStatus.WITH_OWNER, ownerDeadline = future).awaits(OfferEmailSide.OWNER, now),
        )
        assertFalse(
            OfferEntity(status = OfferStatus.WITH_OWNER, ownerDeadline = past).awaits(OfferEmailSide.OWNER, now),
        )
        assertFalse(OfferEntity(status = OfferStatus.DRAFT, ownerDeadline = future).awaits(OfferEmailSide.OWNER, now))
        assertFalse(
            OfferEntity(status = OfferStatus.AWAITING_BUYER, ownerDeadline = future).awaits(OfferEmailSide.OWNER, now),
        )
    }

    @Test
    fun `each side reads its own deadline`() {
        val buyer = OfferEntity(status = OfferStatus.AWAITING_BUYER, deadline = future, ownerDeadline = past)
        val owner = OfferEntity(status = OfferStatus.WITH_OWNER, deadline = past, ownerDeadline = future)

        assertTrue(buyer.awaits(OfferEmailSide.BUYER, now))
        assertTrue(owner.awaits(OfferEmailSide.OWNER, now))
    }
}

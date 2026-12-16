package com.wutsi.ndopify.offer.server.domain

import com.wutsi.ndopify.offer.dto.OfferStatus
import java.time.Instant
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The home's ended-offer rules: each outcome's ending date, the inclusive grace window and a late offer. */
class OfferStatusesTest {
    private val now: Date = Date.from(Instant.parse("2026-12-15T12:00:00Z"))

    private fun ago(days: Long, millis: Long = 0): Date = Date(now.time - days * 86_400_000L - millis)

    @Test
    fun `AC4 - ending dates come from each outcome`() {
        val buyerDeadline = away(2)
        val ownerDeadline = away(1)
        val closed = away(3)
        val withdrawn = away(4)
        val changed = away(5)

        assertEquals(
            ownerDeadline,
            OfferStatuses.endedAt(
                OfferEntity(status = OfferStatus.EXPIRED, deadline = buyerDeadline, ownerDeadline = ownerDeadline),
                now,
            ),
        )
        assertEquals(
            buyerDeadline,
            OfferStatuses.endedAt(OfferEntity(status = OfferStatus.EXPIRED, deadline = buyerDeadline), now),
        )
        assertEquals(
            changed,
            OfferStatuses.endedAt(OfferEntity(status = OfferStatus.BUYER_REFUSED, modifiedAt = changed), now),
        )
        assertEquals(
            closed,
            OfferStatuses.endedAt(OfferEntity(status = OfferStatus.OWNER_REFUSED, closedAt = closed), now),
        )
        assertEquals(
            closed,
            OfferStatuses.endedAt(OfferEntity(status = OfferStatus.CLOSED_BY_ACCEPTANCE, closedAt = closed), now),
        )
        assertEquals(
            withdrawn,
            OfferStatuses.endedAt(OfferEntity(status = OfferStatus.WITHDRAWN, withdrawnAt = withdrawn), now),
        )
        assertEquals(
            closed,
            OfferStatuses.endedAt(
                OfferEntity(status = OfferStatus.OWNER_APPROVED, closedAt = closed, modifiedAt = changed),
                now,
            ),
        )
        assertNull(OfferStatuses.endedAt(OfferEntity(status = OfferStatus.OWNER_APPROVED), now))
        assertNull(OfferStatuses.endedAt(OfferEntity(status = OfferStatus.DRAFT), now))
        assertNull(OfferStatuses.endedAt(OfferEntity(status = OfferStatus.WITH_OWNER, ownerDeadline = away(1)), now))
    }

    @Test
    fun `AC4 - the ended window is inclusive and N days`() {
        val boundary = OfferEntity(status = OfferStatus.BUYER_REFUSED, modifiedAt = ago(3))
        val justBefore = OfferEntity(status = OfferStatus.BUYER_REFUSED, modifiedAt = ago(3, 1))
        val fourDays = OfferEntity(status = OfferStatus.OWNER_REFUSED, closedAt = ago(4))

        assertTrue(OfferStatuses.shownOnHome(boundary, now, 3))
        assertFalse(OfferStatuses.shownOnHome(justBefore, now, 3))
        assertFalse(OfferStatuses.shownOnHome(fourDays, now, 3))
        assertTrue(OfferStatuses.shownOnHome(fourDays, now, 5))
        assertTrue(OfferStatuses.shownOnHome(OfferEntity(status = OfferStatus.WITHDRAWN, withdrawnAt = ago(5)), now, 5))
        assertTrue(OfferStatuses.shownOnHome(OfferEntity(status = OfferStatus.DRAFT), now, 0))
    }

    @Test
    fun `AC4 - a late offer is ended at its passed deadline`() {
        val buyerLate = OfferEntity(status = OfferStatus.AWAITING_BUYER, deadline = ago(1))
        val buyerLateOld = OfferEntity(status = OfferStatus.AWAITING_BUYER, deadline = ago(4))
        val ownerLate = OfferEntity(status = OfferStatus.WITH_OWNER, deadline = ago(10), ownerDeadline = ago(1))
        val ownerLateOld = OfferEntity(status = OfferStatus.WITH_OWNER, deadline = ago(10), ownerDeadline = ago(4))

        assertEquals(OfferStatus.EXPIRED, OfferStatuses.status(buyerLate, now))
        assertEquals(ago(1), OfferStatuses.endedAt(buyerLate, now))
        assertTrue(OfferStatuses.shownOnHome(buyerLate, now, 3))
        assertFalse(OfferStatuses.shownOnHome(buyerLateOld, now, 3))

        assertEquals(OfferStatus.EXPIRED, OfferStatuses.status(ownerLate, now))
        assertEquals(ago(1), OfferStatuses.endedAt(ownerLate, now))
        assertTrue(OfferStatuses.shownOnHome(ownerLate, now, 3))
        assertFalse(OfferStatuses.shownOnHome(ownerLateOld, now, 3))
    }

    private fun away(days: Long): Date = Date(now.time + days * 86_400_000L)
}

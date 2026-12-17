package com.wutsi.ndopify.offer.server.service

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.match.server.domain.MatchEntity
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.server.dao.OfferRepository
import com.wutsi.ndopify.offer.server.domain.OfferEntity
import java.time.Instant
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ClosedListingOfferGraceServiceTest {
    private val now = Date.from(Instant.parse("2026-12-15T12:00:00Z"))
    private val dao = mock<OfferRepository>()

    private fun daysAgo(days: Long, millis: Long = 0): Date =
        Date(now.time - days * 86_400_000L - millis)

    private fun offer(
        id: Long = 1,
        matchId: Long = 100,
        status: OfferStatus,
        createdAt: Date = daysAgo(10),
        deadline: Date? = null,
        ownerDeadline: Date? = null,
        closedAt: Date? = null,
        withdrawnAt: Date? = null,
        modifiedAt: Date = daysAgo(10),
    ) = OfferEntity(
        id = id,
        match = MatchEntity(id = matchId),
        status = status,
        createdAt = createdAt,
        deadline = deadline,
        ownerDeadline = ownerDeadline,
        closedAt = closedAt,
        withdrawnAt = withdrawnAt,
        modifiedAt = modifiedAt,
    )

    private fun kept(offers: List<OfferEntity>, matchIds: Collection<Long> = offers.mapNotNull { it.match.id }.distinct(), days: Long = 3): Set<Long> {
        whenever(dao.findByMatchIdIn(any())).thenReturn(offers)
        return ClosedListingOfferGraceService(dao, days).keptMatchIds(matchIds, now)
    }

    @Test
    fun `AC2 - every ended outcome measures from its own ending date`() {
        val outcomes = listOf(
            offer(id = 1, matchId = 101, status = OfferStatus.EXPIRED, ownerDeadline = daysAgo(2)) to
                offer(id = 11, matchId = 201, status = OfferStatus.EXPIRED, ownerDeadline = daysAgo(4)),
            offer(id = 2, matchId = 102, status = OfferStatus.EXPIRED, deadline = daysAgo(2)) to
                offer(id = 12, matchId = 202, status = OfferStatus.EXPIRED, deadline = daysAgo(4)),
            offer(id = 3, matchId = 103, status = OfferStatus.BUYER_REFUSED, modifiedAt = daysAgo(2)) to
                offer(id = 13, matchId = 203, status = OfferStatus.BUYER_REFUSED, modifiedAt = daysAgo(4)),
            offer(id = 4, matchId = 104, status = OfferStatus.OWNER_REFUSED, closedAt = daysAgo(2)) to
                offer(id = 14, matchId = 204, status = OfferStatus.OWNER_REFUSED, closedAt = daysAgo(4)),
            offer(id = 5, matchId = 105, status = OfferStatus.CLOSED_BY_ACCEPTANCE, closedAt = daysAgo(2)) to
                offer(id = 15, matchId = 205, status = OfferStatus.CLOSED_BY_ACCEPTANCE, closedAt = daysAgo(4)),
            offer(id = 6, matchId = 106, status = OfferStatus.WITHDRAWN, withdrawnAt = daysAgo(2), modifiedAt = daysAgo(2)) to
                offer(id = 16, matchId = 206, status = OfferStatus.WITHDRAWN, withdrawnAt = daysAgo(4), modifiedAt = daysAgo(4)),
            offer(id = 7, matchId = 107, status = OfferStatus.OWNER_APPROVED, closedAt = daysAgo(2)) to
                offer(id = 17, matchId = 207, status = OfferStatus.OWNER_APPROVED, closedAt = daysAgo(4)),
        )
        outcomes.forEach { (keptOffer, oldOffer) ->
            assertEquals(setOf(keptOffer.match.id!!), kept(listOf(keptOffer)), "kept ${keptOffer.status}/${keptOffer.id}")
            assertEquals(emptySet(), kept(listOf(oldOffer)), "old ${oldOffer.status}/${oldOffer.id}")
        }
        listOf(OfferStatus.WITH_OWNER, OfferStatus.AWAITING_BUYER).forEach { status ->
            val live = offer(
                id = 90,
                matchId = 901,
                status = status,
                deadline = Date(now.time + 86_400_000L),
                ownerDeadline = Date(now.time + 86_400_000L),
            )
            assertEquals(emptySet(), kept(listOf(live)), status.name)
        }
    }

    @Test
    fun `AC4 - the window is inclusive and configured`() {
        val exact = offer(id = 1, matchId = 101, status = OfferStatus.EXPIRED, deadline = daysAgo(3))
        assertEquals(setOf(101L), kept(listOf(exact)))

        val justBefore = offer(id = 2, matchId = 102, status = OfferStatus.EXPIRED, deadline = daysAgo(3, millis = 1))
        assertEquals(emptySet(), kept(listOf(justBefore)))

        val fourDays = offer(id = 3, matchId = 103, status = OfferStatus.EXPIRED, deadline = daysAgo(4))
        val sixDays = offer(id = 4, matchId = 104, status = OfferStatus.EXPIRED, deadline = daysAgo(6))
        assertEquals(setOf(103L), kept(listOf(fourDays, sixDays), days = 5))
    }

    @Test
    fun `AC4 - a late offer is ended at its passed deadline`() {
        val lateBuyer = offer(id = 1, matchId = 101, status = OfferStatus.AWAITING_BUYER, deadline = daysAgo(1))
        val oldBuyer = offer(id = 2, matchId = 102, status = OfferStatus.AWAITING_BUYER, deadline = daysAgo(4))
        assertEquals(setOf(101L), kept(listOf(lateBuyer)))
        assertEquals(emptySet(), kept(listOf(oldBuyer)))

        val lateOwner = offer(id = 3, matchId = 103, status = OfferStatus.WITH_OWNER, ownerDeadline = daysAgo(1))
        val oldOwner = offer(id = 4, matchId = 104, status = OfferStatus.WITH_OWNER, ownerDeadline = daysAgo(4))
        assertEquals(setOf(103L), kept(listOf(lateOwner)))
        assertEquals(emptySet(), kept(listOf(oldOwner)))
    }

    @Test
    fun `AC3 - only the newest offer of a match decides`() {
        // Older ended offer beside a newer open one: the match is not kept
        val olderEnded = offer(
            id = 1,
            matchId = 101,
            status = OfferStatus.EXPIRED,
            createdAt = daysAgo(5),
            deadline = daysAgo(1),
        )
        val newerOpen = offer(
            id = 2,
            matchId = 101,
            status = OfferStatus.WITH_OWNER,
            createdAt = daysAgo(1),
            ownerDeadline = now,
        )
        assertEquals(emptySet(), kept(listOf(olderEnded, newerOpen)))

        // Older withdrawn offer beside a newer ended one: the match is kept, from its newest offer
        val olderWithdrawn = offer(
            id = 3,
            matchId = 102,
            status = OfferStatus.WITHDRAWN,
            createdAt = daysAgo(5),
            withdrawnAt = daysAgo(1),
            modifiedAt = daysAgo(1),
        )
        val newerExpired = offer(
            id = 4,
            matchId = 102,
            status = OfferStatus.EXPIRED,
            createdAt = daysAgo(2),
            deadline = daysAgo(2),
        )
        assertEquals(setOf(102L), kept(listOf(olderWithdrawn, newerExpired)))

        // Offers of two matches are filtered independently
        val keptMatch = offer(id = 5, matchId = 103, status = OfferStatus.BUYER_REFUSED, createdAt = daysAgo(2), modifiedAt = daysAgo(2))
        val droppedMatch = offer(id = 6, matchId = 104, status = OfferStatus.BUYER_REFUSED, createdAt = daysAgo(2), modifiedAt = daysAgo(4))
        assertEquals(setOf(103L), kept(listOf(keptMatch, droppedMatch)))
        assertTrue(kept(emptyList(), matchIds = listOf(105L)).isEmpty())
    }
}

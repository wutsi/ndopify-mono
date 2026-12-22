package com.wutsi.ndopify.npc.ui.visit

import com.wutsi.ndopify.customer.dto.CustomerSummary
import com.wutsi.ndopify.listing.dto.ListingSummary
import com.wutsi.ndopify.npc.ui.home.HomeGrace
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures.LOCATIONS
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures.NOW
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures.TENANT
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures.checkedIn
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures.confirmed
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures.customerSummary
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures.date
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures.listingSummary
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures.requested
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures.summary
import com.wutsi.ndopify.npc.ui.visit.VisitFixtures.window
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.dto.VisitSummary
import com.wutsi.ndopify.visit.dto.VisitType
import org.junit.jupiter.api.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VisitCardsTest {
    private fun of(
        visits: List<VisitSummary>,
        listings: Map<Long, ListingSummary>? = mapOf(3012L to listingSummary()),
        customers: Map<Long, CustomerSummary> = mapOf(300L to customerSummary()),
        now: Long = NOW,
        endedFrom: Instant? = HomeGrace.from(now, 7),
    ) = VisitCards.of(visits, listings, customers, LOCATIONS, now, TENANT, VisitFixtures.FORMATTER, endedFrom = endedFrom)

    @Test
    fun `requested card`() {
        val cards = of(listOf(summary(VisitFixtures.requested())))

        val card = cards.requested.single()
        assertEquals(7001L, card.id)
        assertEquals("Sandrine Eboa", card.customerName)
        assertEquals("Sur place", card.type)
        assertNull(card.tag)
        assertEquals("À confirmer", card.stateTag.label)
        assertEquals("warning", card.stateTag.style)
        assertEquals("sam. 7 novembre 2026 à 10:30", card.whenLabel)
        assertEquals("Sur place · Appartement 3 chambres · Bonapriso", card.listing)
        assertEquals("47 h", card.expiresIn)
        assertFalse(card.urgent)
        assertTrue(cards.upcoming.isEmpty())
        assertFalse(cards.unavailable)
    }

    @Test
    fun `requested - urgent`() {
        val visit = summary(
            requested().copy(
                createdAt = date("2026-11-03T20:00:00Z"),
                requestedAt = date("2026-11-05T20:00:00Z"),
            ),
        )

        val card = of(listOf(visit)).requested.single()

        assertTrue(card.urgent)
        assertEquals("10 h", card.expiresIn)
    }

    @Test
    fun `requested - a far slot stays open past the 48 h floor`() {
        val visit = summary(
            requested().copy(
                createdAt = date("2026-11-01T09:00:00Z"),
                requestedAt = date("2026-11-10T09:00:00Z"),
            ),
        )

        val card = of(listOf(visit)).requested.single()

        assertEquals("4 j", card.expiresIn)
    }

    @Test
    fun `upcoming - confirmed and window`() {
        val cards = of(listOf(summary(confirmed()), summary(window())))

        assertEquals(listOf(7001L, 7001L), cards.upcoming.map { it.id })
        val window = cards.upcoming[0]
        assertEquals("À démarrer", window.tag?.label)
        assertEquals("info", window.tag?.style)
        assertEquals("Aujourd'hui · 10:30", window.whenLabel)
        assertNull(window.expiresAt)
        assertNull(window.expiresIn)
        assertFalse(window.urgent)

        val confirmed = cards.upcoming[1]
        assertEquals("Confirmée", confirmed.tag?.label)
        assertEquals("Confirmée", confirmed.stateTag.label)
        assertEquals("sam. 7 novembre 2026 à 10:30", confirmed.whenLabel)
        assertTrue(cards.requested.isEmpty())
    }

    @Test
    fun `upcoming - checked in`() {
        val card = of(listOf(summary(checkedIn()))).upcoming.single()

        assertEquals("En cours depuis 10:05", card.whenLabel)
        assertEquals("En cours", card.tag?.label)
    }

    @Test
    fun `stale requested and confirmed are dropped`() {
        val staleRequest = summary(
            requested().copy(
                createdAt = date("2026-11-03T09:00:00Z"),
                requestedAt = date("2026-11-04T09:00:00Z"),
            ),
        )
        val staleConfirmed = summary(confirmed().copy(scheduledAt = date("2026-11-05T05:00:00Z")))

        val cards = of(listOf(staleRequest, staleConfirmed))

        assertTrue(cards.requested.isEmpty())
        assertTrue(cards.upcoming.isEmpty())
    }

    @Test
    fun `empty`() {
        val cards = of(emptyList())

        assertTrue(cards.requested.isEmpty())
        assertTrue(cards.upcoming.isEmpty())
        assertFalse(cards.unavailable)
    }

    @Test
    fun `visits unavailable`() {
        val cards = VisitCards.of(null, null, emptyMap(), LOCATIONS, NOW, TENANT, VisitFixtures.FORMATTER)

        assertTrue(cards.unavailable)
        assertTrue(cards.requested.isEmpty())
        assertTrue(cards.upcoming.isEmpty())
    }

    @Test
    fun `video visit`() {
        val card = of(listOf(summary(requested().copy(type = com.wutsi.ndopify.visit.dto.VisitType.VIDEO)))).requested.single()

        assertEquals("Visite vidéo", card.type)
    }

    @Test
    fun `missing listing`() {
        val card = of(listOf(summary(requested())), listings = emptyMap()).requested.single()

        assertEquals("Sur place · Annonce n° 3012", card.listing)
    }

    @Test
    fun `missing customer`() {
        val card = of(listOf(summary(requested())), customers = emptyMap()).requested.single()

        assertEquals("Client", card.customerName)
    }

    @Test
    fun `requested card carries its match, state and block wording`() {
        val card = of(listOf(summary(requested()))).requested.single()

        assertEquals(9001L, card.matchId)
        assertEquals(VisitStatus.REQUESTED, card.status)
        assertFalse(card.video)
        assertEquals("Visite demandée", card.kindLabel)
        assertEquals("pour le sam. 7 novembre 2026 à 10:30", card.whenText)
        assertEquals(requested().requestedAt!!.time, card.at)
    }

    @Test
    fun `video request names the video state`() {
        val card = of(listOf(summary(requested().copy(type = VisitType.VIDEO)))).requested.single()

        assertTrue(card.video)
        assertEquals("Visite vidéo demandée", card.kindLabel)
    }

    @Test
    fun `confirmed card says when the visit is`() {
        val card = of(listOf(summary(confirmed()))).upcoming.single()

        assertEquals(VisitStatus.CONFIRMED, card.status)
        assertEquals("Visite confirmée", card.kindLabel)
        assertEquals("le sam. 7 novembre 2026 à 10:30", card.whenText)
    }

    @Test
    fun `checked in card says since when`() {
        val card = of(listOf(summary(checkedIn()))).upcoming.single()

        assertEquals("Visite en cours", card.kindLabel)
        assertEquals("depuis 10:05", card.whenText)
    }

    @Test
    fun `requested card carries its inline confirmation slots`() {
        val card = of(listOf(summary(requested()))).requested.single()

        assertEquals(7, card.days.size)
        assertEquals(25, card.times.size)
        assertEquals("2026-11-07", card.selectedDay)
        assertEquals("10:30", card.selectedTime)
        assertTrue(card.requestedSlotValid)
    }

    @Test
    fun `requested slot outside the window falls back to the first slot`() {
        val card = of(listOf(summary(requested().copy(requestedAt = date("2026-11-20T09:30:00Z"))))).requested.single()

        assertFalse(card.requestedSlotValid)
        assertEquals("2026-11-06", card.selectedDay)
        assertEquals("10:30", card.selectedTime)
    }

    @Test
    fun `upcoming visits are grouped by day`() {
        val cards = of(
            listOf(
                summary(confirmed().copy(id = 7002, scheduledAt = date("2026-11-05T12:00:00Z"))),
                summary(confirmed().copy(id = 7003, scheduledAt = date("2026-11-06T12:00:00Z"))),
                summary(confirmed().copy(id = 7004, scheduledAt = date("2026-11-09T12:00:00Z"))),
            ),
        )

        assertEquals(listOf("Aujourd'hui", "Demain", "lun. 9 novembre"), cards.upcomingGroups.map { it.label })
    }

    @Test
    fun `upcoming visits are capped at four, the rest folded`() {
        val visits = (1..6).map { day ->
            summary(
                confirmed().copy(
                    id = 7000L + day,
                    scheduledAt = date("2026-11-${(5 + day).toString().padStart(2, '0')}T12:00:00Z"),
                ),
            )
        }

        val cards = of(visits)

        assertEquals(6, cards.upcoming.size)
        assertEquals(4, cards.upcomingPreviewGroups.sumOf { it.visits.size })
        assertEquals(2, cards.upcomingMoreCount)
        assertEquals(2, cards.upcomingMoreGroups.sumOf { it.visits.size })
    }

    @Test
    fun `checked-in visits are separated from the upcoming ones`() {
        val cards = of(
            listOf(
                summary(checkedIn().copy(id = 7002)),
                summary(confirmed().copy(id = 7003)),
            ),
        )

        assertEquals(7002L, cards.ongoing.single().id)
        assertEquals(listOf(7002L, 7003L), cards.upcoming.map { it.id })
    }

    @Test
    fun `a co-brokerage visit names the listing agent`() {
        val cards = VisitCards.of(
            listOf(summary(VisitFixtures.confirmed())),
            mapOf(3012L to listingSummary().copy(agentId = VisitFixtures.OTHER_AGENT_ID)),
            mapOf(300L to customerSummary()),
            LOCATIONS,
            VisitFixtures.NOW,
            VisitFixtures.TENANT,
            VisitFixtures.FORMATTER,
            agents = mapOf(VisitFixtures.OTHER_AGENT_ID to VisitFixtures.OTHER_AGENT),
            back = "/#visits-title",
        )

        assertEquals("Clarisse Mbarga", cards.upcoming.single().agent?.name)
        assertEquals("/agent?id=30&back=/%23visits-title", cards.upcoming.single().agent?.profileUrl)
        assertTrue(cards.upcoming.single().coBrokerage)
    }

    @Test
    fun `an own-inventory visit has no agent line`() {
        val cards = VisitCards.of(
            listOf(summary(VisitFixtures.confirmed())),
            mapOf(3012L to listingSummary()),
            mapOf(300L to customerSummary()),
            LOCATIONS,
            VisitFixtures.NOW,
            VisitFixtures.TENANT,
            VisitFixtures.FORMATTER,
            agents = mapOf(VisitFixtures.AGENT_ID to VisitFixtures.OTHER_AGENT),
            back = "/#visits-title",
        )

        assertFalse(cards.upcoming.single().coBrokerage)
        assertNull(cards.upcoming.single().agent)
    }

    @Test
    fun `a readable agent without a name stays unlinked`() {
        val unnamed = VisitFixtures.OTHER_AGENT.copy(
            party = VisitFixtures.OTHER_AGENT.party.copy(firstName = " ", lastName = ""),
        )
        val cards = VisitCards.of(
            listOf(summary(VisitFixtures.confirmed())),
            mapOf(3012L to listingSummary().copy(agentId = VisitFixtures.OTHER_AGENT_ID)),
            mapOf(300L to customerSummary()),
            LOCATIONS,
            VisitFixtures.NOW,
            VisitFixtures.TENANT,
            VisitFixtures.FORMATTER,
            agents = mapOf(VisitFixtures.OTHER_AGENT_ID to unnamed),
            back = "/#visits-title",
        )

        assertTrue(cards.upcoming.single().coBrokerage)
        assertNull(cards.upcoming.single().agent)
    }

    @Test
    fun `an unreadable listing agent keeps the line as un autre agent`() {
        val cards = VisitCards.of(
            listOf(summary(VisitFixtures.confirmed())),
            mapOf(3012L to listingSummary().copy(agentId = VisitFixtures.OTHER_AGENT_ID)),
            mapOf(300L to customerSummary()),
            LOCATIONS,
            VisitFixtures.NOW,
            VisitFixtures.TENANT,
            VisitFixtures.FORMATTER,
            agents = emptyMap(),
            back = "/#visits-title",
        )

        assertTrue(cards.upcoming.single().coBrokerage)
        assertNull(cards.upcoming.single().agent)
    }

    @Test
    fun `AC1 - expired grace card`() {
        val cards = of(listOf(summary(VisitFixtures.expired())))
        val card = cards.expired.single()

        assertEquals(7001L, card.id)
        assertEquals("Sandrine Eboa", card.customerName)
        assertEquals(VisitStatus.EXPIRED, card.status)
        assertEquals(VisitRules.Tag("Expirée", "neutral"), card.tag)
        assertEquals(card.tag, card.stateTag)
        assertEquals("mar. 3 novembre 2026 à 10:30", card.whenLabel)
        assertEquals("Sur place · Appartement 3 chambres · Bonapriso", card.listing)
        assertNull(card.expiresAt)
        assertNull(card.expiresIn)
        assertFalse(card.urgent)
        assertTrue(cards.requested.isEmpty())
        assertTrue(cards.upcoming.isEmpty())
        assertTrue(cards.completed.isEmpty())
    }

    @Test
    fun `AC2 - completed grace card`() {
        val cards = of(listOf(summary(VisitFixtures.completed())))
        val card = cards.completed.single()

        assertEquals(VisitStatus.COMPLETED, card.status)
        assertEquals(VisitRules.Tag("Terminée", "success"), card.tag)
        assertEquals("Aujourd'hui · 10:30", card.whenLabel)
        assertEquals("Sur place · Appartement 3 chambres · Bonapriso", card.listing)
        assertNull(card.expiresAt)
        assertNull(card.expiresIn)
        assertTrue(cards.expired.isEmpty())
    }

    @Test
    fun `AC3 - ended grace sorts newest ended first`() {
        val newerExpired = VisitFixtures.expired().copy(id = 7002) // expiry 2026-11-03T10:00Z
        val olderExpired = VisitFixtures.expired().copy(
            id = 7003,
            createdAt = date("2026-11-01T08:00:00Z"),
            requestedAt = date("2026-11-02T08:00:00Z"),
        ) // expiry 2026-11-03T08:00Z
        val newerCompleted = VisitFixtures.completed().copy(id = 7004) // checked out NOW - 25 min
        val olderCompleted = VisitFixtures.completed().copy(
            id = 7005,
            checkedOutAt = date("2026-11-04T10:00:00Z"),
        )

        val cards = of(
            listOf(summary(newerExpired), summary(olderExpired), summary(newerCompleted), summary(olderCompleted)),
        )

        assertEquals(listOf(7002L, 7003L), cards.expired.map { it.id })
        assertEquals(listOf(7004L, 7005L), cards.completed.map { it.id })
    }

    @Test
    fun `AC3 - grace window and statuses are exact`() {
        val boundaryExpired = VisitFixtures.expired().copy(
            id = 7002,
            createdAt = date("2026-10-20T10:00:00Z"),
            requestedAt = date("2026-10-29T10:00:00Z"),
        ) // expiry = NOW - 7 days exactly
        val oldExpired = VisitFixtures.expired().copy(
            id = 7003,
            createdAt = date("2026-10-20T10:00:00Z"),
            requestedAt = date("2026-10-29T09:59:59Z"),
        )
        val boundaryCompleted = VisitFixtures.completed().copy(
            id = 7004,
            checkedOutAt = date("2026-10-29T10:00:00Z"),
        )
        val oldCompleted = VisitFixtures.completed().copy(
            id = 7005,
            checkedOutAt = date("2026-10-29T09:59:59.999Z"),
        )
        val nullCheckout = VisitFixtures.completed().copy(id = 7006, checkedOutAt = null)
        val cancelled = VisitFixtures.confirmed().copy(
            id = 7007,
            status = VisitStatus.CANCELLED,
            cancelledAt = date("2026-11-05T09:00:00Z"),
        )
        val noShow = VisitFixtures.confirmed().copy(
            id = 7008,
            status = VisitStatus.NO_SHOW,
            scheduledAt = date("2026-11-04T09:00:00Z"),
        )
        val staleRequested = VisitFixtures.requested().copy(
            id = 7009,
            createdAt = date("2026-11-02T10:00:00Z"),
            requestedAt = date("2026-11-03T09:00:00Z"),
        )
        val staleConfirmed = VisitFixtures.confirmed().copy(
            id = 7010,
            scheduledAt = date("2026-11-05T05:00:00Z"),
        )

        val cards = of(
            listOf(
                summary(boundaryExpired), summary(oldExpired), summary(boundaryCompleted),
                summary(oldCompleted), summary(nullCheckout), summary(cancelled), summary(noShow),
                summary(staleRequested), summary(staleConfirmed),
            ),
        )

        assertEquals(listOf(7002L), cards.expired.map { it.id })
        assertEquals(listOf(7004L), cards.completed.map { it.id })
        assertTrue(cards.requested.isEmpty())
        assertTrue(cards.upcoming.isEmpty())
    }

    @Test
    fun `AC8 - visits ended 5 days ago stay, 8 days ago go`() {
        val expired5d = VisitFixtures.expired().copy(
            id = 7010,
            createdAt = date("2026-10-25T10:00:00Z"),
            requestedAt = date("2026-10-31T10:00:00Z"),
        ) // expiry = NOW - 5 days
        val expired8d = VisitFixtures.expired().copy(
            id = 7011,
            createdAt = date("2026-10-22T10:00:00Z"),
            requestedAt = date("2026-10-28T10:00:00Z"),
        ) // expiry = NOW - 8 days
        val completed5d = VisitFixtures.completed().copy(
            id = 7012,
            checkedOutAt = date("2026-10-31T10:00:00Z"),
        )
        val completed8d = VisitFixtures.completed().copy(
            id = 7013,
            checkedOutAt = date("2026-10-28T10:00:00Z"),
        )

        val cards = of(listOf(summary(expired5d), summary(expired8d), summary(completed5d), summary(completed8d)))

        assertEquals(listOf(7010L), cards.expired.map { it.id })
        assertEquals(listOf(7012L), cards.completed.map { it.id })
    }

    @Test
    fun `no grace groups without endedFrom`() {
        val cards = of(
            listOf(summary(VisitFixtures.expired()), summary(VisitFixtures.completed())),
            endedFrom = null,
        )

        assertTrue(cards.expired.isEmpty())
        assertTrue(cards.completed.isEmpty())
    }

    @Test
    fun `AC1 - grace cards keep the co-brokerage agent footer and fallbacks`() {
        val card = VisitCards.of(
            listOf(summary(VisitFixtures.expired().copy(listingId = 3012, customerId = 999))),
            mapOf(3012L to listingSummary().copy(agentId = VisitFixtures.OTHER_AGENT_ID)),
            emptyMap(),
            LOCATIONS,
            NOW,
            TENANT,
            VisitFixtures.FORMATTER,
            agents = mapOf(VisitFixtures.OTHER_AGENT_ID to VisitFixtures.OTHER_AGENT),
            back = "/#visits-title",
            endedFrom = HomeGrace.from(NOW, 7),
        ).expired.single()

        assertEquals("Client", card.customerName)
        assertEquals("Sur place · Appartement 3 chambres · Bonapriso", card.listing)
        assertTrue(card.coBrokerage)
        assertEquals("Clarisse Mbarga", card.agent?.name)
        assertEquals("/agent?id=30&back=/%23visits-title", card.agent?.profileUrl)
    }

    @Test
    fun `a requested card carries where its form posts`() {
        fun requested(back: String?) = VisitCards.of(
            listOf(VisitFixtures.summary(requested())),
            emptyMap(),
            emptyMap(),
            LOCATIONS,
            NOW,
            TENANT,
            VisitFixtures.FORMATTER,
            back = back,
        ).requested.single()

        assertEquals(
            "/visits/7001/schedule?back=/mandates/201%23matches-title",
            requested("/mandates/201#matches-title").scheduleUrl,
        )
        assertNull(requested(null).scheduleUrl)
        assertNull(
            VisitCards.of(
                listOf(VisitFixtures.summary(confirmed())),
                emptyMap(),
                emptyMap(),
                LOCATIONS,
                NOW,
                TENANT,
                VisitFixtures.FORMATTER,
                back = "/mandates/201#matches-title",
            ).upcoming.single().scheduleUrl,
        )
    }

    @Test
    fun `AC1 - a visit card's link returns to its origin`() {
        val cards = VisitCards.of(
            listOf(VisitFixtures.summary(requested())),
            emptyMap(),
            emptyMap(),
            LOCATIONS,
            NOW,
            TENANT,
            VisitFixtures.FORMATTER,
            back = "/mandates/204#matches-title",
        )
        assertEquals("/visits/7001?back=/mandates/204%23matches-title", cards.requested.single().visitUrl)
        assertEquals(
            "/visits/7001?back=/%23visits-title",
            VisitCards.of(
                listOf(VisitFixtures.summary(requested())), emptyMap(), emptyMap(), LOCATIONS, NOW, TENANT,
                VisitFixtures.FORMATTER, back = "/#visits-title",
            ).requested.single().visitUrl,
        )
        assertEquals(
            "/visits/7001",
            VisitCards.of(listOf(VisitFixtures.summary(requested())), emptyMap(), emptyMap(), LOCATIONS, NOW, TENANT,
                VisitFixtures.FORMATTER).requested.single().visitUrl,
        )
    }
}

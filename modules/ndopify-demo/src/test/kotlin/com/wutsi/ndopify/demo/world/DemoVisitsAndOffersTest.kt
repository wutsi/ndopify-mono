package com.wutsi.ndopify.demo.world

import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.dto.VisitType
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DemoVisitsAndOffersTest {
    private val douala = ZoneId.of("Africa/Douala")

    private fun world(start: String): DemoVisitsAndOffers {
        val world = DemoWorld(Clock.fixed(Instant.parse(start), ZoneOffset.UTC))
        val mandates = DemoMandates(world, Personas(world))
        return DemoVisitsAndOffers(world, mandates, DemoListings(world, mandates))
    }

    @Test
    fun `AC8 - the visit is confirmed, on site, two days ahead at 10 00`() {
        // A start late in the evening and one early in the morning: the slot is 10:00 Douala two days later in both
        listOf("2026-12-18T22:30:00Z", "2026-03-10T05:00:00Z").forEach { start ->
            val world = world(start)
            val startedAt = Instant.parse(start)
            val visit = world.visit(DemoVisitsAndOffers.UPCOMING_VISIT)!!

            assertEquals(VisitStatus.CONFIRMED, visit.status)
            assertEquals(VisitType.ON_SITE, visit.type)
            assertEquals(DemoListings.ACCEPTED_MATCH, visit.matchId)
            assertEquals(DemoMandates.APPROVED_RENTAL, visit.mandateId)
            assertEquals(5101L, visit.listingId)
            assertEquals(Personas.BUSY_AGENT_ID, visit.agentId)
            assertEquals(DemoMandates.TENANT_CUSTOMER, visit.customerId)

            val slot = visit.scheduledAt!!.toInstant()
            assertTrue(Duration.between(startedAt, slot) > Duration.ofHours(24), "$start: $slot")
            assertEquals(LocalTime.of(10, 0), slot.atZone(douala).toLocalTime(), start)
            assertTrue(!visit.createdAt.toInstant().isAfter(slot), start)
            assertTrue(!visit.requestedAt.toInstant().isAfter(slot), start)
            assertTrue(visit.createdAt.toInstant().isBefore(startedAt), start)
            assertTrue(!visit.note.isNullOrBlank(), start)
            assertEquals(1L, visit.version)

            assertNull(visit.code)
            assertNull(visit.address)
            assertNull(visit.latitude)
            assertNull(visit.longitude)
        }
    }

    @Test
    fun `AC8 - the visit fee is the rental contract's`() {
        val start = "2026-12-18T22:30:00Z"
        val world = DemoWorld(Clock.fixed(Instant.parse(start), ZoneOffset.UTC))
        val mandates = DemoMandates(world, Personas(world))
        val visit = DemoVisitsAndOffers(world, mandates, DemoListings(world, mandates))
            .visit(DemoVisitsAndOffers.UPCOMING_VISIT)!!

        val contract = mandates.contracts.single { it.id == DemoMandates.RENTAL_CONTRACT }
        assertEquals(contract.visitFee, visit.visitFee)
        assertEquals(5_000L, visit.visitFee.amount)
        assertEquals("XAF", visit.visitFee.currency)
    }

    @Test
    fun `AC8 - the draft is a rental offer the server would accept`() {
        val start = "2026-12-18T22:30:00Z"
        val clock = Clock.fixed(Instant.parse(start), ZoneOffset.UTC)
        val world = DemoWorld(clock)
        val mandates = DemoMandates(world, Personas(world))
        val listings = DemoListings(world, mandates)
        val offer = DemoVisitsAndOffers(world, mandates, listings).offer(DemoVisitsAndOffers.DRAFT_OFFER)!!

        assertEquals(OfferStatus.DRAFT, offer.status)
        assertEquals(ListingType.RENTAL, offer.listingType)
        assertEquals(DemoMandates.APPROVED_RENTAL, offer.mandateId)
        assertEquals(DemoListings.ACCEPTED_MATCH, offer.matchId)
        assertEquals(MatchStatus.ACCEPTED, listings.match(offer.matchId)!!.status)
        val listing = listings.listing(offer.listingId)!!
        assertEquals(5101L, listing.id)
        assertEquals(ListingStatus.PUBLISHED, listing.status)
        assertEquals(listing.price, offer.price.amount)
        assertEquals(240_000L, offer.price.amount)
        assertEquals(12, offer.leaseTerm)
        assertEquals(3, offer.advanceRent)
        assertEquals(2, offer.securityDeposit)
        assertNull(offer.earnestMoney)
        assertTrue(!offer.comment.isNullOrBlank())

        assertTrue(offer.documentIds.isEmpty())
        assertTrue(offer.documents.isEmpty())
        assertTrue(offer.signatures.isEmpty())
        assertNull(offer.sentAt)
        assertNull(offer.deadline)

        assertTrue(offer.createdAt.toInstant().isBefore(world.startedAt))
        assertTrue(offer.modifiedAt.toInstant().isBefore(world.startedAt))
        assertTrue(!offer.modifiedAt.before(offer.createdAt))
        assertEquals(1L, offer.version)
        val year = world.startedAt.atZone(douala).year
        assertTrue(Regex("^OFF-$year-\\d{6}$").matches(offer.number), offer.number)

        assertEquals("Marc Locataire (démo)", offer.customerName)
        assertTrue(offer.sellerName.endsWith("(démo)"), offer.sellerName)
        assertEquals(DemoListings.OTHER_AGENT_ID, offer.sellerAgentId)
        assertEquals(Personas.BUSY_AGENT_ID, offer.buyerAgentId)
    }

    @Test
    fun `AC8 - nothing of #768 and #769 changed`() {
        val world = DemoWorld(Clock.fixed(Instant.parse("2026-12-18T22:30:00Z"), ZoneOffset.UTC))
        val mandates = DemoMandates(world, Personas(world))
        val listings = DemoListings(world, mandates)
        DemoVisitsAndOffers(world, mandates, listings)

        assertEquals(listOf(2001L, 2002L, 2003L, 2004L), mandates.customers.map { it.id })
        assertEquals(
            listOf(
                MatchStatus.ACCEPTED,
                MatchStatus.ACTIVE,
                MatchStatus.SHORTLISTED,
                MatchStatus.PROPOSED,
                MatchStatus.EXPIRED,
                MatchStatus.REJECTED,
            ),
            listings.matches.filter { it.id != DemoListings.SENT_OFFER_MATCH }.map { it.status },
        )
    }

    @Test
    fun `the summaries carry the same-named fields`() {
        val world = world("2026-12-18T22:30:00Z")
        val visit = world.visits.single()
        val offer = world.offers.single { it.id == DemoVisitsAndOffers.DRAFT_OFFER }

        val visitSummary = world.summary(visit)
        assertEquals(visit.id, visitSummary.id)
        assertEquals(visit.status, visitSummary.status)
        assertEquals(visit.scheduledAt, visitSummary.scheduledAt)
        assertEquals(visit.version, visitSummary.version)

        val offerSummary = world.summary(offer)
        assertEquals(offer.id, offerSummary.id)
        assertEquals(offer.number, offerSummary.number)
        assertEquals(offer.price, offerSummary.price)
        assertEquals(offer.customerName, offerSummary.customerName)
        assertNull(offerSummary.buyerSignedAt)
    }

    @Test
    fun `a visit is upcoming as the server counts it`() {
        val world = world("2026-12-18T22:30:00Z")
        val visit = world.visits.single()
        val slot = visit.scheduledAt!!.toInstant()

        assertTrue(world.isUpcoming(visit, slot.minus(Duration.ofDays(1))), "confirmed, ahead")
        assertTrue(world.isUpcoming(visit, slot.plus(Duration.ofHours(4))), "confirmed, at the window's end")
        assertTrue(!world.isUpcoming(visit, slot.plus(Duration.ofHours(5))), "confirmed, past its window")

        val requested = visit.copy(status = VisitStatus.REQUESTED, scheduledAt = null)
        val created = requested.createdAt.toInstant()
        assertTrue(world.isUpcoming(requested, created.plus(Duration.ofHours(47))), "requested, young")
        assertTrue(world.isUpcoming(requested, slot.minus(Duration.ofHours(1))), "requested, its slot ahead")
        assertTrue(!world.isUpcoming(requested, slot.plus(Duration.ofHours(1))), "requested, expired")

        assertTrue(world.isUpcoming(visit.copy(status = VisitStatus.CHECKED_IN), slot.plus(Duration.ofDays(9))))
        assertTrue(!world.isUpcoming(visit.copy(status = VisitStatus.COMPLETED), slot))
    }

    @Test
    fun `AC9 - the sent offer awaits the buyer`() {
        val start = Instant.parse("2026-12-18T22:30:00Z")
        val world = world("2026-12-18T22:30:00Z")
        val offer = world.offer(DemoVisitsAndOffers.SENT_OFFER)!!

        assertEquals(OfferStatus.AWAITING_BUYER, offer.status)
        assertEquals(ListingType.RENTAL, offer.listingType)
        assertEquals(DemoMandates.APPROVED_RENTAL, offer.mandateId)
        assertEquals(DemoListings.SENT_OFFER_MATCH, offer.matchId)
        assertEquals(DemoListings.SENT_OFFER_LISTING, offer.listingId)
        assertEquals(Money(230_000, "XAF", PeriodicityType.MONTHLY), offer.price)
        assertEquals(12, offer.leaseTerm)
        assertEquals(3, offer.advanceRent)
        assertEquals(2, offer.securityDeposit)
        assertNull(offer.earnestMoney)
        assertTrue(offer.comment!!.isNotBlank())
        assertTrue(offer.documentIds.isEmpty())
        assertEquals("Marc Locataire (démo)", offer.customerName)
        assertTrue(offer.sellerName.endsWith("(démo)"))
        assertEquals(DemoListings.OTHER_AGENT_ID, offer.sellerAgentId)
        assertEquals(1003L, offer.buyerAgentId)
        assertEquals("OFF-2026-000002", offer.number)
        assertEquals(start.minus(Duration.ofDays(2)), offer.createdAt.toInstant())
        assertEquals(start.minus(Duration.ofDays(1)), offer.sentAt!!.toInstant())
        assertEquals(offer.sentAt, offer.modifiedAt)
        assertEquals(offer.sentAt!!.toInstant().plus(Duration.ofDays(7)), offer.deadline!!.toInstant())
        assertTrue(offer.deadline!!.toInstant().isAfter(start))
        assertEquals(2L, offer.version)
        assertTrue(offer.signatures.isEmpty())

        assertEquals(offer, world.byLink(DemoVisitsAndOffers.SENT_OFFER_LINK))
        assertNull(world.byLink("9001"))
        assertNull(world.byLink("00000000-0000-4000-8000-000000000000"))
        val hash = world.contentHash(offer)
        assertTrue(Regex("^[0-9a-f]{64}$").matches(hash), hash)
        assertEquals(hash, world("2026-12-18T22:30:00Z").contentHash(world.offer(DemoVisitsAndOffers.SENT_OFFER)!!))

        val draft = world.offer(DemoVisitsAndOffers.DRAFT_OFFER)!!
        assertEquals(OfferStatus.DRAFT, draft.status)
        assertNull(draft.sentAt)
        assertEquals(DemoListings.ACCEPTED_MATCH, draft.matchId)
        assertEquals(DemoVisitsAndOffers.UPCOMING_VISIT, world.visits.single().id)
    }
}

package com.wutsi.ndopify.sandbox.world

import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.offer.dto.OfferCloseReason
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SandboxVisitsAndOffersTest {
    private val douala = ZoneId.of("Africa/Douala")

    private fun world(start: String): SandboxVisitsAndOffers {
        val world = SandboxWorld(Clock.fixed(Instant.parse(start), ZoneOffset.UTC))
        val mandates = SandboxMandates(world, Personas(world))
        return SandboxVisitsAndOffers(world, mandates, SandboxListings(world, mandates))
    }

    @Test
    fun `AC8 - the visit is confirmed, on site, two days ahead at 10 00`() {
        // A start late in the evening and one early in the morning: the slot is 10:00 Douala two days later in both
        listOf("2026-12-18T22:30:00Z", "2026-03-10T05:00:00Z").forEach { start ->
            val world = world(start)
            val startedAt = Instant.parse(start)
            val visit = world.visit(SandboxVisitsAndOffers.UPCOMING_VISIT)!!

            assertEquals(VisitStatus.CONFIRMED, visit.status)
            assertEquals(VisitType.ON_SITE, visit.type)
            assertEquals(SandboxListings.ACCEPTED_MATCH, visit.matchId)
            assertEquals(SandboxMandates.APPROVED_RENTAL, visit.mandateId)
            assertEquals(5101L, visit.listingId)
            assertEquals(Personas.BUSY_AGENT_ID, visit.agentId)
            assertEquals(SandboxMandates.TENANT_CUSTOMER, visit.customerId)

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
    fun `AC8 - the visit fee is the search mandate's`() {
        val start = "2026-12-18T22:30:00Z"
        val world = SandboxWorld(Clock.fixed(Instant.parse(start), ZoneOffset.UTC))
        val mandates = SandboxMandates(world, Personas(world))
        val visit = SandboxVisitsAndOffers(world, mandates, SandboxListings(world, mandates))
            .visit(SandboxVisitsAndOffers.UPCOMING_VISIT)!!

        val mandate = mandates.mandates.single { it.id == SandboxMandates.APPROVED_RENTAL }
        assertEquals(mandate.visitFee, visit.visitFee)
        assertEquals(5_000L, visit.visitFee.amount)
        assertEquals("XAF", visit.visitFee.currency)
    }

    @Test
    fun `AC8 - the draft is a rental offer the server would accept`() {
        val start = "2026-12-18T22:30:00Z"
        val clock = Clock.fixed(Instant.parse(start), ZoneOffset.UTC)
        val world = SandboxWorld(clock)
        val mandates = SandboxMandates(world, Personas(world))
        val listings = SandboxListings(world, mandates)
        val offer = SandboxVisitsAndOffers(world, mandates, listings).offer(SandboxVisitsAndOffers.DRAFT_OFFER)!!

        assertEquals(OfferStatus.DRAFT, offer.status)
        assertEquals(ListingType.RENTAL, offer.listingType)
        assertEquals(SandboxMandates.APPROVED_RENTAL, offer.mandateId)
        assertEquals(SandboxListings.ACCEPTED_MATCH, offer.matchId)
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
        assertEquals(SandboxListings.OTHER_AGENT_ID, offer.sellerAgentId)
        assertEquals(Personas.BUSY_AGENT_ID, offer.buyerAgentId)
    }

    @Test
    fun `AC8 - nothing of #768 and #769 changed`() {
        val world = SandboxWorld(Clock.fixed(Instant.parse("2026-12-18T22:30:00Z"), ZoneOffset.UTC))
        val mandates = SandboxMandates(world, Personas(world))
        val listings = SandboxListings(world, mandates)
        SandboxVisitsAndOffers(world, mandates, listings)

        assertEquals(listOf(2001L, 2002L, 2003L, 2004L), mandates.customers.take(4).map { it.id })
        assertEquals(
            listOf(
                MatchStatus.ACCEPTED,
                MatchStatus.ACTIVE,
                MatchStatus.SHORTLISTED,
                MatchStatus.PROPOSED,
                MatchStatus.EXPIRED,
                MatchStatus.REJECTED,
            ),
            listings.matches.filter { it.id < SandboxListings.SENT_OFFER_MATCH }.map { it.status },
        )
    }

    @Test
    fun `the summaries carry the same-named fields`() {
        val world = world("2026-12-18T22:30:00Z")
        val visit = world.visit(SandboxVisitsAndOffers.UPCOMING_VISIT)!!
        val offer = world.offers.single { it.id == SandboxVisitsAndOffers.DRAFT_OFFER }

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
        val visit = world.visit(SandboxVisitsAndOffers.UPCOMING_VISIT)!!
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
        val offer = world.offer(SandboxVisitsAndOffers.SENT_OFFER)!!

        assertEquals(OfferStatus.AWAITING_BUYER, offer.status)
        assertEquals(ListingType.RENTAL, offer.listingType)
        assertEquals(SandboxMandates.APPROVED_RENTAL, offer.mandateId)
        assertEquals(SandboxListings.SENT_OFFER_MATCH, offer.matchId)
        assertEquals(SandboxListings.SENT_OFFER_LISTING, offer.listingId)
        assertEquals(Money(230_000, "XAF", PeriodicityType.MONTHLY), offer.price)
        assertEquals(12, offer.leaseTerm)
        assertEquals(3, offer.advanceRent)
        assertEquals(2, offer.securityDeposit)
        assertNull(offer.earnestMoney)
        assertTrue(offer.comment!!.isNotBlank())
        assertTrue(offer.documentIds.isEmpty())
        assertEquals("Marc Locataire (démo)", offer.customerName)
        assertTrue(offer.sellerName.endsWith("(démo)"))
        assertEquals(SandboxListings.OTHER_AGENT_ID, offer.sellerAgentId)
        assertEquals(1003L, offer.buyerAgentId)
        assertEquals("OFF-2026-000002", offer.number)
        assertEquals(start.minus(Duration.ofDays(2)), offer.createdAt.toInstant())
        assertEquals(start.minus(Duration.ofDays(1)), offer.sentAt!!.toInstant())
        assertEquals(offer.sentAt, offer.modifiedAt)
        assertEquals(offer.sentAt!!.toInstant().plus(Duration.ofDays(7)), offer.deadline!!.toInstant())
        assertTrue(offer.deadline!!.toInstant().isAfter(start))
        assertEquals(2L, offer.version)
        assertTrue(offer.signatures.isEmpty())

        assertEquals(offer, world.byLink(SandboxVisitsAndOffers.SENT_OFFER_LINK))
        assertNull(world.byLink("9001"))
        assertNull(world.byLink("00000000-0000-4000-8000-000000000000"))
        val hash = world.contentHash(offer)
        assertTrue(Regex("^[0-9a-f]{64}$").matches(hash), hash)
        assertEquals(hash, world("2026-12-18T22:30:00Z").contentHash(world.offer(SandboxVisitsAndOffers.SENT_OFFER)!!))

        val draft = world.offer(SandboxVisitsAndOffers.DRAFT_OFFER)!!
        assertEquals(OfferStatus.DRAFT, draft.status)
        assertNull(draft.sentAt)
        assertEquals(SandboxListings.ACCEPTED_MATCH, draft.matchId)
        assertEquals(SandboxVisitsAndOffers.UPCOMING_VISIT, world.visits.single { it.matchId == draft.matchId }.id)
    }

    @Test
    fun `AC8 - the two accepted Lease offers are received on the busy agent's listings`() {
        val world = world("2026-12-18T22:30:00Z")
        val empty = world.offer(SandboxVisitsAndOffers.LEASE_EMPTY_OFFER)!!
        val draft = world.offer(SandboxVisitsAndOffers.LEASE_DRAFT_OFFER)!!

        listOf(
            Triple(empty, 5113L, SandboxMandates.LEASE_EMPTY_SEARCH),
            Triple(draft, 5114L, SandboxMandates.LEASE_DRAFT_SEARCH),
        ).forEach { (offer, listingId, searchId) ->
            assertEquals(OfferStatus.OWNER_APPROVED, offer.status)
            assertEquals(ListingType.RENTAL, offer.listingType)
            assertEquals(listingId, offer.listingId)
            assertEquals(searchId, offer.mandateId)
            assertEquals(SandboxMandates.LEASE_RENT, offer.price.amount)
            assertEquals("XAF", offer.price.currency)
            assertEquals(PeriodicityType.MONTHLY, offer.price.periodicity)
            assertEquals(2, offer.advanceRent)
            assertEquals(3, offer.securityDeposit)
            assertEquals(12, offer.leaseTerm)
            assertNull(offer.closedAt)
            assertEquals("Marc Locataire (démo)", offer.customerName)
            assertEquals("Nadine Bailleur (démo)", offer.sellerName)
            assertEquals(Personas.BUSY_AGENT_ID, offer.sellerAgentId)
            assertEquals(SandboxListings.OTHER_AGENT_ID, offer.buyerAgentId)
            assertTrue(offer.createdAt.toInstant().isBefore(Instant.parse("2026-12-18T22:30:00Z")))
        }

        assertEquals(
            listOf(SandboxVisitsAndOffers.LEASE_EMPTY_OFFER),
            world.searchByListingMandate(SandboxMandates.LEASE_EMPTY_MANDATE).map { it.id },
        )
        assertEquals(
            listOf(SandboxVisitsAndOffers.LEASE_DRAFT_OFFER),
            world.searchByListingMandate(SandboxMandates.LEASE_DRAFT_MANDATE).map { it.id },
        )
        assertTrue(world.searchByListingMandate(SandboxMandates.APPROVED_LETTING).isEmpty())
        assertEquals(SandboxVisitsAndOffers.LEASE_EMPTY_OFFER, world.currentAcceptedOffer(SandboxMandates.LEASE_EMPTY_MANDATE)!!.id)
        assertEquals(SandboxVisitsAndOffers.LEASE_DRAFT_OFFER, world.currentAcceptedOffer(SandboxMandates.LEASE_DRAFT_MANDATE)!!.id)
    }

    @Test
    fun `AC7 - the cancelled Lease agreement's accepted Offer is received on its listing`() {
        val world = world("2026-12-18T22:30:00Z")
        val offer = world.offer(SandboxVisitsAndOffers.LEASE_CANCELLED_OFFER)!!

        assertEquals(OfferStatus.OWNER_APPROVED, offer.status)
        assertEquals(ListingType.RENTAL, offer.listingType)
        assertEquals(SandboxListings.LEASE_CANCELLED_LISTING, offer.listingId)
        assertEquals(SandboxMandates.LEASE_CANCELLED_SEARCH, offer.mandateId)
        assertEquals(SandboxMandates.LEASE_RENT, offer.price.amount)
        assertEquals(2, offer.advanceRent)
        assertEquals(3, offer.securityDeposit)
        assertEquals(12, offer.leaseTerm)
        assertNull(offer.closedAt)
        assertEquals("Marc Locataire (démo)", offer.customerName)
        assertEquals("Nadine Bailleur (démo)", offer.sellerName)
        assertEquals(
            listOf(SandboxVisitsAndOffers.LEASE_CANCELLED_OFFER),
            world.searchByListingMandate(SandboxMandates.LEASE_CANCELLED_MANDATE).map { it.id },
        )
        assertEquals(
            SandboxVisitsAndOffers.LEASE_CANCELLED_OFFER,
            world.currentAcceptedOffer(SandboxMandates.LEASE_CANCELLED_MANDATE)!!.id,
        )
    }

    @Test
    fun `AC5 - the closed Deals' offers are closed accepted Offers`() {
        val world = SandboxWorld(Clock.fixed(Instant.parse("2026-12-18T22:30:00Z"), ZoneOffset.UTC))
        val mandates = SandboxMandates(world, Personas(world))
        val visitsAndOffers = SandboxVisitsAndOffers(world, mandates, SandboxListings(world, mandates))

        listOf(
            Triple(SandboxVisitsAndOffers.CLOSED_SALE_OFFER, SandboxListings.CLOSED_SALE_LISTING, SandboxListings.CLOSED_SALE_MATCH),
            Triple(SandboxVisitsAndOffers.CLOSED_CO_BROKERED_OFFER, SandboxListings.CLOSED_CO_BROKERED_LISTING, SandboxListings.CLOSED_CO_BROKERED_MATCH),
            Triple(SandboxVisitsAndOffers.CLOSED_NO_RATE_OFFER, SandboxListings.CLOSED_NO_RATE_LISTING, SandboxListings.CLOSED_NO_RATE_MATCH),
            Triple(SandboxVisitsAndOffers.CLOSED_RENTAL_OFFER, SandboxListings.CLOSED_RENTAL_LISTING, SandboxListings.CLOSED_RENTAL_MATCH),
        ).forEach { (id, listingId, matchId) ->
            val offer = visitsAndOffers.offer(id)!!
            assertEquals(OfferStatus.OWNER_APPROVED, offer.status, "$id")
            assertEquals(listingId, offer.listingId, "$id")
            assertEquals(matchId, offer.matchId, "$id")
            assertEquals(OfferCloseReason.DEAL_CLOSED, offer.closeReason, "$id")
            assertNotNull(offer.closedAt, "$id")
            assertTrue(offer.closedAt!!.toInstant().isBefore(world.startedAt), "$id")
            assertTrue(!offer.closedAt!!.before(offer.createdAt), "$id")
        }
    }

    @Test
    fun `AC6 - one request is bookable and the other no longer is, whatever the start's hour`() {
        // 22:30Z is 23:30 in Douala and 23:30Z the next day there; 05:00Z is before both slots, 15:00Z after the start day's
        listOf("2026-12-18T22:30:00Z", "2026-12-18T23:30:00Z", "2026-03-10T05:00:00Z", "2026-03-10T15:00:00Z").forEach { start ->
            val world = world(start)
            val startedAt = Instant.parse(start)
            val today = startedAt.atZone(douala).toLocalDate()

            val bookable = world.visit(SandboxVisitsAndOffers.REQUESTED_VISIT)!!
            val unbookable = world.visit(SandboxVisitsAndOffers.UNBOOKABLE_VISIT)!!
            listOf(bookable, unbookable).forEach { visit ->
                assertEquals(VisitStatus.REQUESTED, visit.status, start)
                assertEquals(VisitType.ON_SITE, visit.type, start)
                assertNull(visit.scheduledAt, start)
                assertNull(visit.code, start)
                assertEquals(SandboxMandates.TENANT_CUSTOMER, visit.customerId, start)
                assertEquals(Personas.BUSY_AGENT_ID, visit.agentId, start)

                // The server's VisitSlots when the visit was asked for: one of the 7 days from the day after
                val asked = visit.createdAt.toInstant().atZone(douala).toLocalDate()
                val slotDay = visit.requestedAt.toInstant().atZone(douala).toLocalDate()
                assertTrue(slotDay in asked.plusDays(1)..asked.plusDays(7), "$start: $slotDay asked on $asked")
                assertTrue(visit.createdAt.toInstant().isBefore(startedAt), start)
                // Open for the 12 hours a sandbox token lasts, and more
                assertTrue(world.isUpcoming(visit, startedAt.plus(Duration.ofHours(23))), start)
            }

            // Bookable now and after a midnight; the other one never: the bookable days start tomorrow
            val bookableSlot = bookable.requestedAt.toInstant().atZone(douala)
            assertEquals(today.plusDays(3), bookableSlot.toLocalDate(), start)
            assertEquals(LocalTime.of(10, 30), bookableSlot.toLocalTime(), start)
            val unbookableSlot = unbookable.requestedAt.toInstant().atZone(douala)
            assertEquals(today, unbookableSlot.toLocalDate(), start)
            assertEquals(LocalTime.of(14, 30), unbookableSlot.toLocalTime(), start)
        }
    }

    @Test
    fun `AC6 - each requested visit has an accepted match of its own on a published listing`() {
        val world = SandboxWorld(Clock.fixed(Instant.parse("2026-12-18T22:30:00Z"), ZoneOffset.UTC))
        val mandates = SandboxMandates(world, Personas(world))
        val listings = SandboxListings(world, mandates)
        val visits = SandboxVisitsAndOffers(world, mandates, listings).visits

        assertEquals(listOf(8001L, 8002L, 8003L, 8004L, 8005L), visits.map { it.id })
        assertEquals(visits.size, visits.map { it.matchId }.distinct().size)
        visits.filter { it.status == VisitStatus.REQUESTED }.forEach { visit ->
            val match = listings.match(visit.matchId)!!
            assertEquals(MatchStatus.ACCEPTED, match.status)
            assertEquals(match.listingId, visit.listingId)
            assertEquals(match.mandateId, visit.mandateId)
            assertEquals(ListingStatus.PUBLISHED, listings.listing(match.listingId)!!.status)
            assertTrue(match.answeredAt!!.before(visit.createdAt), "${visit.id}")
        }
        // The new closed listings come after them, so every earlier listing keeps its position and its rotated photos
        assertEquals(
            listOf(
                SandboxListings.REQUESTED_VISIT_LISTING,
                SandboxListings.UNBOOKABLE_VISIT_LISTING,
                SandboxListings.CLOSED_SALE_LISTING,
                SandboxListings.CLOSED_CO_BROKERED_LISTING,
                SandboxListings.CLOSED_NO_RATE_LISTING,
                SandboxListings.CLOSED_RENTAL_LISTING,
            ),
            listings.listings.takeLast(6).map { it.id },
        )
    }

    @Test
    fun `AC6 - the own listing's visits are open and in the server's states, whatever the start's hour`() {
        listOf("2026-12-18T22:30:00Z", "2026-12-18T23:30:00Z", "2026-03-10T05:00:00Z", "2026-03-10T15:00:00Z").forEach { start ->
            val world = SandboxWorld(Clock.fixed(Instant.parse(start), ZoneOffset.UTC))
            val mandates = SandboxMandates(world, Personas(world))
            val listings = SandboxListings(world, mandates)
            val visits = SandboxVisitsAndOffers(world, mandates, listings)
            val today = world.startedAt.atZone(douala).toLocalDate()

            val confirmed = visits.visit(SandboxVisitsAndOffers.OWN_VISIT)!!
            val requested = visits.visit(SandboxVisitsAndOffers.OWN_REQUESTED_VISIT)!!
            assertEquals(VisitStatus.CONFIRMED, confirmed.status, start)
            assertEquals(confirmed.requestedAt, confirmed.scheduledAt, start)
            assertEquals(SandboxMandates.VISITING_CUSTOMER, confirmed.customerId, start)
            assertEquals(VisitStatus.REQUESTED, requested.status, start)
            assertNull(requested.scheduledAt, start)
            assertEquals(SandboxMandates.REQUESTING_CUSTOMER, requested.customerId, start)

            val slots = mapOf(
                confirmed to today.plusDays(3).atTime(15, 0),
                requested to today.plusDays(4).atTime(11, 0),
            )
            slots.forEach { (visit, slot) ->
                assertEquals(VisitType.ON_SITE, visit.type, start)
                assertEquals(slot, visit.requestedAt.toInstant().atZone(douala).toLocalDateTime(), start)
                // The server's VisitSlots when the visit was asked for: one of the 7 days from the day after
                val asked = visit.createdAt.toInstant().atZone(douala).toLocalDate()
                assertTrue(slot.toLocalDate() in asked.plusDays(1)..asked.plusDays(7), "$start: $slot asked on $asked")
                assertTrue(visits.isUpcoming(visit, world.startedAt.plus(Duration.ofHours(23))), start)

                // The busy agent on both sides: its listing, its customer's search
                val listing = listings.listing(visit.listingId)!!
                assertEquals(SandboxListings.LETTING_LISTING, listing.id, start)
                assertEquals(Personas.BUSY_AGENT_ID, listing.agentId, start)
                assertEquals(Personas.BUSY_AGENT_ID, visit.agentId, start)
                val match = listings.match(visit.matchId)!!
                assertEquals(MatchStatus.ACCEPTED, match.status, start)
                assertEquals(visit.mandateId, match.mandateId, start)
                assertEquals(false, match.coBrokerage, start)
                assertTrue(!match.createdAt.before(listing.publishedAt), start)
                assertTrue(match.answeredAt!!.before(visit.createdAt), start)
            }
        }
    }
}

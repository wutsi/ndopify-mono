package com.wutsi.ndopify.sandbox.world

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.listing.dto.FurnitureType
import com.wutsi.ndopify.listing.dto.ImageStatus
import com.wutsi.ndopify.listing.dto.ListingSectionStatus
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SandboxListingsTest {
    private val clock = Clock.fixed(Instant.parse("2026-03-10T09:00:00Z"), ZoneOffset.UTC)
    private val world = SandboxWorld(clock)
    private val mandates = SandboxMandates(world, Personas(world))
    private val listings = SandboxListings(world, mandates)

    @Test
    fun `AC8 - the listings are synthetic and dated from the start`() {
        val agent = listings.otherAgent
        assertEquals(SandboxListings.OTHER_AGENT_ID, agent.id)
        assertTrue(agent.party.lastName.endsWith("(démo)"), agent.party.lastName)
        assertTrue(agent.party.email.endsWith("@demo.invalid"), agent.party.email)
        assertTrue(Regex("^\\+23769900000[0-9]$").matches(agent.whatsappNumber!!), agent.whatsappNumber)
        assertTrue(Personas(world).all().none { it.agent?.id == agent.id }, "the other agent is never a persona")

        val start = world.startedAt
        val locations = SandboxLocations.all.map { it.id }.toSet()
        listings.listings.forEach { listing ->
            listOfNotNull(listing.publishedAt, listing.verifiedAt, listing.createdAt, listing.modifiedAt).forEach {
                assertTrue(it.toInstant().isBefore(start), "${listing.id}")
            }
            assertTrue(listing.cityId in locations, "${listing.id}")
            assertTrue(listing.neighborhoodId in locations, "${listing.id}")
            listings.images(listing.id).forEach { image ->
                assertTrue(image.url.startsWith("http://localhost:8090/sandbox/images/"), image.url)
                assertTrue(image.url.substringAfterLast('/') in SandboxListings.IMAGE_FILES, image.url)
                assertTrue(image.variants.all { it.url == image.url }, image.url)
                assertEquals(image.url, image.socialUrl)
            }
        }
    }

    @Test
    fun `AC8 - each listing is in a state the server produces`() {
        val draft = listings.listing(SandboxListings.SALE_LISTING)!!
        assertEquals(ListingStatus.DRAFT, draft.status)
        assertEquals(listOf(ErrorCode.LISTING_NOT_ENOUGH_IMAGES, ErrorCode.LISTING_OUTSIDE_NEIGHBORHOOD), draft.errorCodes)
        assertEquals(
            listOf(ImageStatus.VERIFIED, ImageStatus.REJECTED),
            listings.images(draft.id).map { it.status },
        )
        assertNotNull(listings.images(draft.id).single { it.status == ImageStatus.REJECTED }.errorMessage)
        assertEquals(
            listOf("PHOTOS"),
            draft.sections.filter { it.status == ListingSectionStatus.TO_VERIFY }.map { it.section.name },
        )

        val published = listings.listings.filter { it.status == ListingStatus.PUBLISHED }
        assertEquals(
            (
                listOf(SandboxListings.LETTING_LISTING) + SandboxListings.OTHER_LISTINGS +
                    listOf(
                        SandboxListings.PUBLISHED_SALE_LISTING,
                        SandboxListings.UNDER_OFFER_LISTING,
                        SandboxListings.LEASE_EMPTY_LISTING,
                        SandboxListings.LEASE_DRAFT_LISTING,
                        SandboxListings.LEASE_AWAITING_LISTING,
                        SandboxListings.LEASE_ONE_SIGNED_LISTING,
                        SandboxListings.LEASE_SIGNED_LISTING,
                        SandboxListings.LEASE_EXPIRED_LISTING,
                        SandboxListings.LEASE_CANCELLED_LISTING,
                    )
            ).sorted(),
            published.map { it.id }.sorted(),
        )
        published.forEach { listing ->
            val images = listings.images(listing.id)
            assertEquals(SandboxListings.MIN_IMAGES, images.size, "${listing.id}")
            assertTrue(images.all { it.status == ImageStatus.VERIFIED }, "${listing.id}")
            assertTrue(images.any { it.id == listing.heroImageId }, "${listing.id}")
            assertTrue(listing.url!!.startsWith("/douala/"), listing.url)
            assertNotNull(listing.title)
            assertTrue(listing.sections.all { it.status == ListingSectionStatus.VERIFIED }, "${listing.id}")
        }

        listings.listings.forEach { listing ->
            val mandate = mandates.mandates.single { it.id == listing.mandateId }
            assertEquals(MandateType.LISTING, mandate.mandateType, "${listing.id}")
            assertEquals(mandate.agentId, listing.agentId, "${listing.id}")
        }
        assertEquals(listings.listings.size, listings.listings.map { it.mandateId }.distinct().size)
    }

    @Test
    fun `AC4 - one match per stage, each on a published listing`() {
        val matches = listings.matches
        assertEquals(
            listOf(
                MatchStatus.ACCEPTED,
                MatchStatus.ACTIVE,
                MatchStatus.SHORTLISTED,
                MatchStatus.PROPOSED,
                MatchStatus.EXPIRED,
                MatchStatus.REJECTED,
                MatchStatus.ACCEPTED,
                MatchStatus.ACCEPTED,
                MatchStatus.ACCEPTED,
                MatchStatus.ACCEPTED,
                MatchStatus.ACCEPTED,
                MatchStatus.ACCEPTED,
                MatchStatus.ACCEPTED,
                MatchStatus.ACCEPTED,
                MatchStatus.ACCEPTED,
            ),
            matches.map { it.status },
        )
        val closedMatches = setOf(
            SandboxListings.CLOSED_SALE_MATCH,
            SandboxListings.CLOSED_CO_BROKERED_MATCH,
            SandboxListings.CLOSED_NO_RATE_MATCH,
            SandboxListings.CLOSED_RENTAL_MATCH,
        )
        matches.forEach { match ->
            val listing = listings.listing(match.listingId)!!
            val search = mandates.mandates.single { it.id == match.mandateId }
            if (match.id in closedMatches) {
                assertTrue(listing.status in setOf(ListingStatus.SOLD, ListingStatus.RENTED), "${match.id}")
            } else {
                assertEquals(ListingStatus.PUBLISHED, listing.status, "${match.id}")
            }
            assertEquals(MandateType.SEARCH, search.mandateType, "${match.id}")
            assertEquals(listing.price, match.listingPrice, "${match.id}")
            assertEquals(search.agentId, match.agentId, "${match.id}")
            assertEquals(listing.agentId != search.agentId, match.coBrokerage, "${match.id}")
        }
        val own = matches.filter { !it.coBrokerage }
        assertEquals(
            listOf(
                SandboxListings.PROPOSED_MATCH,
                SandboxListings.OWN_VISIT_MATCH,
                SandboxListings.OWN_REQUESTED_VISIT_MATCH,
                SandboxListings.CLOSED_SALE_MATCH,
            ),
            own.map { it.id },
        )
        assertTrue(own.all { listings.listing(it.listingId)!!.agentId == Personas.BUSY_AGENT_ID })
        assertEquals("PRICE", matches.single { it.status == MatchStatus.REJECTED }.rejectionReasonCode!!.name)
    }

    @Test
    fun `AC5 - the closed listings are SOLD or RENTED on the busy agent's closed mandates`() {
        val expected = mapOf(
            SandboxListings.CLOSED_SALE_LISTING to (ListingStatus.SOLD to SandboxMandates.CLOSED_SAME_AGENT_LISTING),
            SandboxListings.CLOSED_CO_BROKERED_LISTING to (ListingStatus.RENTED to SandboxMandates.CLOSED_CO_BROKERED_LISTING),
            SandboxListings.CLOSED_NO_RATE_LISTING to (ListingStatus.RENTED to SandboxMandates.CLOSED_NO_RATE_LISTING),
            SandboxListings.CLOSED_RENTAL_LISTING to (ListingStatus.RENTED to SandboxMandates.CLOSED_RENTAL_LISTING),
        )
        expected.forEach { (id, pair) ->
            val listing = listings.listing(id)!!
            assertEquals(pair.first, listing.status, "$id")
            assertEquals(pair.second, listing.mandateId, "$id")
            assertNotNull(listing.closedAt, "$id")
            assertEquals(MandateStatus.CLOSED, mandates.mandates.single { it.id == listing.mandateId }.status, "$id")
            assertEquals(listing.closedAt, mandates.mandates.single { it.id == listing.mandateId }.closedAt, "$id")
        }
        assertEquals(SandboxListings.OTHER_AGENT_ID, listings.listing(SandboxListings.CLOSED_RENTAL_LISTING)!!.agentId)
    }

    @Test
    fun `AC8 - the match dates are before the start`() {
        val start = world.startedAt
        listings.matches.forEach { match ->
            listOfNotNull(match.createdAt, match.modifiedAt, match.proposedAt, match.answeredAt).forEach {
                assertTrue(it.toInstant().isBefore(start), "${match.id}")
            }
        }
        val sent = setOf(MatchStatus.PROPOSED, MatchStatus.ACCEPTED, MatchStatus.REJECTED, MatchStatus.EXPIRED)
        listings.matches.forEach { match -> assertEquals(match.status in sent, match.proposedAt != null, "${match.id}") }

        val expired = listings.matches.single { it.status == MatchStatus.EXPIRED }
        val window = Duration.ofDays(SandboxListings.PROPOSAL_EXPIRE_DAYS)
        assertTrue(expired.proposedAt!!.toInstant().plus(window).isBefore(start.minus(Duration.ofHours(12))))
        val pending = listings.matches.single { it.status == MatchStatus.PROPOSED }
        assertTrue(pending.proposedAt!!.toInstant().plus(window).isAfter(start))
    }

    @Test
    fun `AC3 - the stats and co-brokerage shares are the server's`() {
        assertEquals(2, listings.stats(SandboxListings.LETTING_LISTING).interested)
        assertEquals(1, listings.stats(5101L).interested)

        val other = listings.coBrokerage(5101L)
        assertEquals(SandboxListings.CO_BROKERAGE_RATE, other.rate)
        assertEquals(240_000L * 12, other.base!!.amount)
        assertEquals(
            SandboxCommissions.coBrokerage(SandboxListings.OTHER_COMMISSION_RATE, 240_000L * 12, SandboxListings.CO_BROKERAGE_RATE),
            other.amount!!.amount,
        )
        assertEquals(mandates.coBrokerage(SandboxMandates.APPROVED_LETTING), listings.coBrokerage(SandboxListings.LETTING_LISTING))
        assertEquals(mandates.coBrokerage(SandboxMandates.APPROVED_SALE), listings.coBrokerage(SandboxListings.SALE_LISTING))
    }

    @Test
    fun `the summary copies its listing's fields`() {
        val listing = listings.listing(SandboxListings.LETTING_LISTING)!!
        val summary = listings.summary(listing)
        assertEquals(listing.id, summary.id)
        assertEquals(listing.status, summary.status)
        assertEquals(listing.price, summary.price)
        assertEquals(listing.heroImageId, summary.heroImageId)
        assertEquals(listing.url, summary.url)
    }

    @Test
    fun `AC9 - the sent offer's listing and match`() {
        val listing = listings.listing(SandboxListings.SENT_OFFER_LISTING)!!
        assertEquals(ListingStatus.PUBLISHED, listing.status)
        assertEquals(ListingType.RENTAL, listing.listingType)
        assertEquals(SandboxLocations.BONANJO, listing.neighborhoodId)
        assertEquals(2, listing.rooms)
        assertEquals(FurnitureType.FULLY_FURNISHED, listing.furnitureType)
        assertEquals(230_000L, listing.price)
        assertEquals("XAF", listing.currencyCode)
        assertEquals(SandboxListings.OTHER_AGENT_ID, listing.agentId)
        assertEquals(3106L, listing.mandateId)
        assertTrue(SandboxListings.SENT_OFFER_LISTING in SandboxListings.OTHER_LISTINGS)
        assertTrue(3106L in SandboxMandates.OTHER_MANDATES)
        val mandate = mandates.mandates.single { it.id == 3106L }
        assertEquals(MandateType.LISTING, mandate.mandateType)
        assertEquals(listOf(SandboxLocations.BONANJO), mandate.neighborhoodIds)
        val images = listings.images(listing.id)
        assertEquals(SandboxListings.MIN_IMAGES, images.size)
        assertTrue(images.all { it.status == ImageStatus.VERIFIED && it.url.substringAfterLast("/") in SandboxListings.IMAGE_FILES })

        val match = listings.match(SandboxListings.SENT_OFFER_MATCH)!!
        assertEquals(MatchStatus.ACCEPTED, match.status)
        assertEquals(SandboxMandates.APPROVED_RENTAL, match.mandateId)
        assertEquals(SandboxListings.SENT_OFFER_LISTING, match.listingId)
        assertEquals(world.daysAgo(6), match.createdAt)
        assertEquals(world.daysAgo(4), match.answeredAt)
        assertTrue(match.coBrokerage)

        assertEquals(
            mapOf(6001L to 5101L, 6002L to 5102L, 6003L to 5103L, 6004L to 5004L, 6005L to 5104L, 6006L to 5105L),
            listings.matches.filter { it.id < SandboxListings.SENT_OFFER_MATCH }.associate { it.id to it.listingId },
        )
    }

    @Test
    fun `AC10 - the public site's listings are the other agent's, in the server's states`() {
        val expected = mapOf(
            SandboxListings.PUBLISHED_SALE_LISTING to (ListingStatus.PUBLISHED to MandateStatus.APPROVED),
            SandboxListings.UNDER_OFFER_LISTING to (ListingStatus.PUBLISHED to MandateStatus.UNDER_OFFER),
            SandboxListings.SOLD_LISTING to (ListingStatus.SOLD to MandateStatus.CLOSED),
            SandboxListings.RENTED_LISTING to (ListingStatus.RENTED to MandateStatus.CLOSED),
        )
        assertEquals(expected.keys.toList(), SandboxListings.PUBLIC_SITE_LISTINGS)

        expected.forEach { (id, states) ->
            val listing = listings.listing(id)!!
            val mandate = mandates.mandates.single { it.id == listing.mandateId }
            assertEquals(states.first, listing.status, "$id")
            assertEquals(states.second, mandate.status, "$id")
            assertEquals(mandate.status == MandateStatus.UNDER_OFFER, listing.underOffer, "$id")
            assertEquals(SandboxListings.OTHER_AGENT_ID, listing.agentId, "$id")
            assertEquals(SandboxListings.OTHER_AGENT_ID, mandate.agentId, "$id")
            assertEquals(MandateType.LISTING, mandate.mandateType, "$id")
            assertEquals(mandate.listingType, listing.listingType, "$id")
            assertNull(mandate.contractId, "$id")
            assertTrue(mandates.customers.none { it.id == mandate.customerId }, "$id")
            assertTrue(mandate.id in SandboxMandates.PUBLIC_SITE_MANDATES, "$id")
            assertFalse(mandate.id in SandboxMandates.OTHER_MANDATES, "$id")
            assertTrue(listings.matches.none { it.listingId == id }, "$id")
            assertTrue(Regex("^/douala/(akwa|bonanjo|bonapriso)/listing/$id/[a-z0-9-]+$").matches(listing.url!!), listing.url)

            val images = listings.images(id)
            assertEquals(SandboxListings.MIN_IMAGES, images.size, "$id")
            assertTrue(images.all { it.status == ImageStatus.VERIFIED }, "$id")
            assertTrue(images.any { it.id == listing.heroImageId }, "$id")

            val start = world.startedAt
            assertTrue(listing.publishedAt!!.toInstant().isBefore(start), "$id")
            if (listing.status == ListingStatus.PUBLISHED) {
                assertNull(listing.closedAt, "$id")
                assertNull(mandate.closedAt, "$id")
            } else {
                assertTrue(listing.closedAt!!.after(listing.publishedAt), "$id")
                assertTrue(listing.closedAt!!.toInstant().isBefore(start), "$id")
                assertEquals(listing.closedAt, mandate.closedAt, "$id")
            }
        }

        // A sale has no monthly period and no lease
        listOf(SandboxListings.PUBLISHED_SALE_LISTING, SandboxListings.UNDER_OFFER_LISTING, SandboxListings.SOLD_LISTING).forEach { id ->
            val sale = listings.listing(id)!!
            assertEquals(ListingType.SALE, sale.listingType, "$id")
            assertEquals(PeriodicityType.NONE, sale.pricePeriodicityType, "$id")
            assertNull(sale.leaseTerm, "$id")
            assertNull(sale.securityDeposit, "$id")
        }
        val rented = listings.listing(SandboxListings.RENTED_LISTING)!!
        assertEquals(ListingType.RENTAL, rented.listingType)
        assertEquals(PeriodicityType.MONTHLY, rented.pricePeriodicityType)
    }

    @Test
    fun `AC10 - no image id is shared between listings`() {
        val ids = listings.listings.flatMap { listings.images(it.id) }.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
    }
}

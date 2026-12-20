package com.wutsi.ndopify.npc.ui.mandate

import com.wutsi.ndopify.contract.dto.Contract
import com.wutsi.ndopify.customer.dto.CustomerSummary
import com.wutsi.ndopify.listing.dto.ListingStats
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingSummary
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.listing.dto.MovingPeriod
import com.wutsi.ndopify.listing.dto.PropertyCategory
import com.wutsi.ndopify.listing.dto.PropertyType
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStats
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.npc.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.npc.ui.home.HomeGrace
import com.wutsi.ndopify.npc.ui.listing.ListingLineView
import com.wutsi.ndopify.npc.ui.listing.ListingRules
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.AKWA
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.BONAPRISO
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.DOUALA
import com.wutsi.ndopify.npc.ui.profile.ProfileFixtures.LOCATIONS
import com.wutsi.ndopify.party.dto.Party
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import java.time.Instant
import java.time.LocalDate
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MandateCardsTest {
    companion object {
        val NOW: Long = Instant.parse("2026-10-18T10:00:00Z").toEpochMilli()
        val NAMES = LOCATIONS.associateBy { it.id }

        /** An ASSIGNED search of the agent of ProfileFixtures. */
        val MANDATE = Mandate(
            id = 201,
            customerId = 555,
            agentId = 20,
            status = MandateStatus.ASSIGNED,
            mandateType = MandateType.SEARCH,
            propertyCategory = PropertyCategory.RESIDENTIAL,
            propertyType = PropertyType.HOUSE,
            cityId = DOUALA,
            neighborhoodIds = listOf(BONAPRISO, AKWA),
            rooms = "3",
            price = Money(250000, "XAF", PeriodicityType.MONTHLY),
            movingPeriod = MovingPeriod.WITHIN_3_MONTHS,
            comments = "Près d'une école",
        )

        /** The mandate's contract, shared with the mandate page tests. */
        val CONTRACT = Contract(
            id = "c-201",
            signatureRequestedAt = Date.from(Instant.parse("2026-10-15T10:00:00Z")),
            signatureDeadline = Date.from(Instant.parse("2026-10-22T10:00:00Z")),
            validUntil = Date.from(Instant.parse("2027-03-28T10:00:00Z")),
        )
    }

    private fun card(
        mandate: Mandate = MANDATE,
        listings: Map<Long, ListingSummary>? = emptyMap(),
        mandateStats: Map<Long, MandateStats>? = null,
        stats: Map<Long, ListingStats>? = null,
        customers: Map<Long, CustomerSummary>? = null,
    ) = MandateCards.of(mandate, listings, NAMES, FORMATTER, mandateStats, stats, customers)

    @Test
    fun assigned() {
        val card = card()

        assertEquals(201L, card.id)
        assertEquals("Locataire · Maison", card.title)
        assertEquals(MandateRules.Tag("Assigné", "info"), card.tag)
        assertEquals(
            listOf(
                "Secteurs" to "Bonapriso, Akwa",
                "Budget" to "250K\u00a0FCFA / mois",
                "Emménagement" to "Dans 1 à 3\u00a0mois",
            ),
            card.facts,
        )
    }

    @Test
    fun `a sale listing's card reads the price and the availability`() {
        val card = card(
            mandate = MANDATE.copy(
                mandateType = MandateType.LISTING,
                listingType = ListingType.SALE,
                propertyType = PropertyType.LAND,
                rooms = null,
                comments = null,
                price = Money(45_000_000, "XAF", PeriodicityType.NONE),
                availableFrom = LocalDate.of(2026, 12, 1),
            ),
        )

        assertTrue(card.sale)
        assertEquals("Propriétaire · Terrain", card.title)
        assertEquals(
            listOf(
                "Secteurs" to "Bonapriso, Akwa",
                "Prix" to "45M\u00a0FCFA",
                "Disponibilité" to "Dès le 01 déc. 2026",
            ),
            card.facts,
        )
    }

    @Test
    fun `a sale search's card words the buyer`() {
        val card = card(
            mandate = MANDATE.copy(
                listingType = ListingType.SALE,
                price = Money(15_000_000, "XAF", PeriodicityType.NONE),
            ),
        )

        assertTrue(card.sale)
        assertEquals("Acheteur · Maison", card.title)
        assertEquals(listOf("Secteurs", "Budget", "Achat prévu"), card.facts.map { it.first })
        assertEquals("15M\u00a0FCFA", card.facts[1].second)
    }

    @Test
    fun `a rental's card facts leave its lease term out`() {
        val card = card(mandate = MANDATE.copy(listingType = ListingType.RENTAL, leaseTerm = 12))

        assertEquals(listOf("Secteurs", "Budget", "Emménagement"), card.facts.map { it.first })
    }

    @Test
    fun `a rental card is unchanged`() {
        assertFalse(card().sale)
    }

    @Test
    fun `pending approval`() {
        val card = card(mandate = MANDATE.copy(status = MandateStatus.PENDING_APPROVAL))

        assertEquals(MandateRules.Tag("En approbation", "warning"), card.tag)
    }

    @Test
    fun approved() {
        val mandate = MANDATE.copy(
            status = MandateStatus.APPROVED,
            mandateType = MandateType.LISTING,
            neighborhoodIds = listOf(BONAPRISO),
        )

        val card = card(
            mandate = mandate,
            listings = mapOf(201L to ListingSummary(id = 501, mandateId = 201, status = ListingStatus.PUBLISHED)),
            stats = mapOf(501L to ListingStats(501, 2, 0, 3, 2)),
        )

        assertEquals("Propriétaire · Maison", card.title)
        assertEquals(MandateRules.Tag("Actif", "success"), card.tag)
        assertEquals(
            listOf("Secteur" to "Bonapriso", "Loyer" to "250K\u00a0FCFA / mois", "Disponibilité" to "Dans 1 à 3\u00a0mois"),
            card.facts,
        )
        assertEquals("2\u00A0intéressés · 3\u00A0visites · 2\u00A0offres", card.stats)
    }

    /** A landlord's signed mandate (203), with [listing] as the listings' search returns it. */
    private fun listed(listing: ListingSummary?, stats: Map<Long, ListingStats>? = emptyMap()): MandateCardView =
        card(
            mandate = MANDATE.copy(id = 203, status = MandateStatus.APPROVED, mandateType = MandateType.LISTING),
            listings = listOfNotNull(listing).associateBy { it.mandateId },
            stats = stats,
        )

    @Test
    fun `listing published - activity`() {
        val published = ListingSummary(id = 501, mandateId = 203, status = ListingStatus.PUBLISHED)

        assertEquals("2\u00A0intéressés · 3\u00A0visites · 3\u00A0offres", listed(published, mapOf(501L to ListingStats(501, 2, 1, 2, 3))).stats)
        assertNull(listed(published, mapOf(501L to ListingStats(501, 0, 0, 0))).stats)
        assertEquals(
            "2\u00A0visites",
            listed(published, mapOf(501L to ListingStats(501, 0, 0, 2))).stats,
        )
        assertNull(listed(published, mapOf(502L to ListingStats(502, 2, 0, 0))).stats) // No row for 501
        assertNull(listed(published, null).stats) // Unavailable
        assertNull(listed(published.copy(status = ListingStatus.DRAFT), mapOf(501L to ListingStats(501, 2, 0, 0))).stats)
        assertNull(listed(null).stats)
    }

    @Test
    fun `listing to create`() {
        val card = listed(null)

        assertEquals(ListingLineView("Annonce", "/mandates/203", ListingRules.Tag("À créer", "neutral")), card.listing)
    }

    @Test
    fun `listing in draft`() {
        val card = listed(ListingSummary(id = 501, mandateId = 203, status = ListingStatus.DRAFT))

        assertEquals(ListingLineView("Annonce", "/listings/501", ListingRules.Tag("Brouillon", "info")), card.listing)
    }

    @Test
    fun `listing sent`() {
        val card = listed(ListingSummary(id = 501, mandateId = 203, status = ListingStatus.UNDER_VERIFICATION))

        assertEquals(ListingRules.Tag("En vérification", "warning"), card.listing?.tag)
    }

    @Test
    fun `listing published`() {
        val publishedAt = Date.from(Instant.parse("2026-10-16T10:00:00Z"))
        val card = listed(ListingSummary(id = 501, mandateId = 203, status = ListingStatus.PUBLISHED, publishedAt = publishedAt))

        assertEquals(ListingRules.Tag("Publiée le ${FORMATTER.date(publishedAt)}", "success"), card.listing?.tag)
    }

    @Test
    fun `listings unavailable - no line`() {
        val card = card(mandate = MANDATE.copy(id = 203, status = MandateStatus.APPROVED, mandateType = MandateType.LISTING), listings = null)

        assertNull(card.listing)
    }

    @Test
    fun `search - no listing line`() {
        val card = card(mandate = MANDATE.copy(status = MandateStatus.APPROVED))

        assertNull(card.listing)
    }

    @Test
    fun `whole city`() {
        val card = card(mandate = MANDATE.copy(neighborhoodIds = emptyList()))

        assertEquals("Secteur" to "Douala", card.facts[0])
    }

    @Test
    fun `whole city without its name`() {
        val card = MandateCards.of(MANDATE.copy(neighborhoodIds = emptyList()), emptyMap(), emptyMap(), FORMATTER)

        assertEquals("Secteur" to "Toute la ville", card.facts[0])
    }

    // Search stats

    @Test
    fun `search stats`() {
        val approved = MANDATE.copy(status = MandateStatus.APPROVED)
        val card = card(
            mandate = approved,
            mandateStats = mapOf(201L to MandateStats(201, properties = 3, interested = 1, upcomingVisits = 1, completedVisits = 2, offers = 2)),
        )

        assertEquals("3\u00A0biens · 1\u00A0intéressé · 3\u00A0visites · 2\u00A0offres", card.searchStats?.label)
        assertEquals("/mandates/201#matches-title", card.searchStats?.url)
    }

    @Test
    fun `search stats - unavailable`() {
        assertNull(card(MANDATE.copy(status = MandateStatus.APPROVED), mandateStats = null).searchStats)
    }

    @Test
    fun `search stats - no match`() {
        val card = card(
            mandate = MANDATE.copy(status = MandateStatus.APPROVED),
            mandateStats = mapOf(201L to MandateStats(201)),
        )

        assertNull(card.searchStats)
    }

    @Test
    fun `not an approved search - no stats`() {
        assertNull(card(MANDATE, mandateStats = mapOf(201L to MandateStats(201, 3, 1, 0, 0))).searchStats)
    }

    // The card's title and the home page's order

    @Test
    fun `client name leads`() {
        val customer = CustomerSummary(id = 555, party = Party(firstName = "Sandrine", lastName = "Eboa"))

        assertEquals("Sandrine Eboa", card(customers = mapOf(555L to customer)).clientName)
    }

    @Test
    fun `no customer - no client name`() {
        assertNull(card().clientName)
        assertNull(card(customers = emptyMap()).clientName)
    }

    @Test
    fun `order - actionable first, newest within a status`() {
        val mandates = listOf(
            MANDATE.copy(id = 1, status = MandateStatus.APPROVED, createdAt = Date(1000)),
            MANDATE.copy(id = 2, status = MandateStatus.ASSIGNED, createdAt = Date(500)),
            MANDATE.copy(id = 3, status = MandateStatus.PENDING_APPROVAL, createdAt = Date(2000)),
            MANDATE.copy(id = 4, status = MandateStatus.ASSIGNED, createdAt = Date(1500)),
        )

        assertEquals(listOf(4L, 2L, 3L, 1L), MandateCards.order(mandates).map { it.id })
    }

    // Under offer (#550)

    @Test
    fun `order - under offer after approved`() {
        val mandates = listOf(
            MANDATE.copy(id = 1, status = MandateStatus.APPROVED, createdAt = Date(1000)),
            MANDATE.copy(id = 2, status = MandateStatus.UNDER_OFFER, createdAt = Date(2000)),
        )

        assertEquals(listOf(1L, 2L), MandateCards.order(mandates).map { it.id })
    }

    @Test
    fun `order - under offer before a status the home does not load`() {
        val mandates = listOf(
            MANDATE.copy(id = 1, status = MandateStatus.UNDER_OFFER, createdAt = Date(1000)),
            MANDATE.copy(id = 2, status = MandateStatus.PENDING_ASSIGNMENT, createdAt = Date(2000)),
        )

        assertEquals(listOf(1L, 2L), MandateCards.order(mandates).map { it.id })
    }

    @Test
    fun `under offer - the Sous offre tag`() {
        assertEquals(
            MandateRules.Tag("Sous offre", "success"),
            card(mandate = MANDATE.copy(status = MandateStatus.UNDER_OFFER)).tag,
        )
    }

    @Test
    fun `an under-offer listing keeps its listing line and activity`() {
        val card = card(
            mandate = MANDATE.copy(id = 203, status = MandateStatus.UNDER_OFFER, mandateType = MandateType.LISTING),
            listings = mapOf(203L to ListingSummary(id = 501, mandateId = 203, status = ListingStatus.PUBLISHED)),
            stats = mapOf(501L to ListingStats(501, 2, 0, 3)),
        )

        assertNotNull(card.listing)
        assertEquals("2\u00A0intéressés · 3\u00A0visites", card.stats)
    }

    @Test
    fun `an under-offer search has no activity line`() {
        val card = card(
            mandate = MANDATE.copy(status = MandateStatus.UNDER_OFFER),
            mandateStats = mapOf(201L to MandateStats(201, 3, 1, 1, 2)),
        )

        assertNull(card.searchStats)
    }

    // Terminés (#732)

    @Test
    fun `AC1 - closed mandate ended card`() {
        val closedAt = Date.from(Instant.parse("2026-12-14T09:30:00Z"))
        val closed = MANDATE.copy(
            id = 313,
            status = MandateStatus.CLOSED,
            mandateType = MandateType.LISTING,
            closedAt = closedAt,
        )
        val customer = CustomerSummary(id = 555, party = Party(firstName = "Sandrine", lastName = "Eboa"))
        val card = card(
            mandate = closed,
            listings = mapOf(313L to ListingSummary(id = 501, mandateId = 313, status = ListingStatus.PUBLISHED)),
            mandateStats = mapOf(313L to MandateStats(313, 3, 1, 1, 2)),
            stats = mapOf(501L to ListingStats(501, 2, 1, 2)),
            customers = mapOf(555L to customer),
        )

        assertEquals(MandateRules.Tag("Clôturé", "neutral"), card.tag)
        assertEquals("Clôturé le " + FORMATTER.date(closedAt), card.closedOn)
        assertNull(card.listing)
        assertNull(card.stats)
        assertNull(card.searchStats)
        assertEquals("Sandrine Eboa", card.clientName)
        assertEquals("Propriétaire · Maison", card.title)
        assertEquals(
            listOf(
                "Secteurs" to "Bonapriso, Akwa",
                "Loyer" to "250K\u00A0FCFA / mois",
                "Disponibilité" to "Dans 1 à 3\u00A0mois",
            ),
            card.facts,
        )
    }

    @Test
    fun `AC2 - cancelled mandate ended card`() {
        val closedAt = Date.from(Instant.parse("2026-12-13T08:15:00Z"))
        val cancelled = MANDATE.copy(id = 311, status = MandateStatus.CANCELLED, closedAt = closedAt)

        val card = card(mandate = cancelled)

        assertEquals(MandateRules.Tag("Annulé", "neutral"), card.tag)
        assertEquals("Annulé le " + FORMATTER.date(closedAt), card.closedOn)
        assertNull(card.listing)
        assertNull(card.stats)
        assertNull(card.searchStats)
    }

    @Test
    fun `AC3 - ended window, statuses and order are exact`() {
        val from = HomeGrace.from(NOW, 7)
        val at = from.toEpochMilli()
        val older = MANDATE.copy(id = 703, status = MandateStatus.CLOSED, closedAt = Date(at))
        val boundary = MANDATE.copy(id = 704, status = MandateStatus.CLOSED, closedAt = Date(at))
        val cancelledLater = MANDATE.copy(
            id = 702,
            status = MandateStatus.CANCELLED,
            closedAt = Date(at + 86_400_000L),
        )
        val closedLater = MANDATE.copy(
            id = 701,
            status = MandateStatus.CLOSED,
            closedAt = Date(at + 86_400_000L),
        )
        val justBefore = MANDATE.copy(id = 705, status = MandateStatus.CLOSED, closedAt = Date(at - 1))
        val withoutClosedAt = MANDATE.copy(id = 706, status = MandateStatus.CANCELLED, closedAt = null)
        val assignedWithClosedAt = MANDATE.copy(id = 707, status = MandateStatus.ASSIGNED, closedAt = Date(at + 1))
        val approvedWithClosedAt = MANDATE.copy(id = 708, status = MandateStatus.APPROVED, closedAt = Date(at + 1))

        val ended = MandateCards.ended(
            listOf(
                older,
                cancelledLater,
                boundary,
                justBefore,
                closedLater,
                withoutClosedAt,
                assignedWithClosedAt,
                approvedWithClosedAt,
            ),
            from,
        )

        assertEquals(listOf(702L, 701L, 704L, 703L), ended.map { it.id })
    }

    @Test
    fun `an active card keeps closedOn null`() {
        assertNull(card().closedOn)
        assertNull(card(mandate = MANDATE.copy(status = MandateStatus.APPROVED)).closedOn)
    }
}

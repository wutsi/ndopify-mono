package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.npc.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.npc.ui.mandate.MandateLabels
import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.OfferSummary
import com.wutsi.ndopify.offer.dto.SearchAgentOffersResponse
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.refdata.dto.PeriodicityType
import org.junit.jupiter.api.Test
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeOfferViewsTest {
    private val ownListing = OfferFixtures.RENTAL_LISTING_SUMMARY.copy(agentId = 20L)
    private val otherListing = OfferFixtures.RENTAL_LISTING_SUMMARY.copy(id = 3013, mandateId = 302, agentId = 30L)
    private val listings = mapOf(ownListing.id to ownListing, otherListing.id to otherListing)

    private fun summary(
        status: OfferStatus,
        id: Long = 8002,
        modifiedAt: Date = OfferFixtures.DECIDED,
        createdAt: Date = OfferFixtures.CREATED,
        customerName: String = "Sandrine Eboa",
        listingId: Long = ownListing.id,
        buyerSignedAt: Date? = OfferFixtures.DECIDED,
        ownerDecidedAt: Date? = OfferFixtures.DECIDED,
        ownerDeadline: Date? = OfferFixtures.DEADLINE,
        closedAt: Date? = null,
        closeReason: OfferCloseReason = OfferCloseReason.UNKNOWN,
        price: Money = Money(235_000, "XAF", PeriodicityType.MONTHLY),
        listingType: ListingType = ListingType.RENTAL,
    ) = OfferSummary(
        id = id,
        number = "OFF-2026-000042",
        mandateId = 204,
        listingId = listingId,
        status = status,
        listingType = listingType,
        price = price,
        createdAt = createdAt,
        modifiedAt = modifiedAt,
        customerName = customerName,
        buyerSignedAt = buyerSignedAt,
        ownerDecidedAt = ownerDecidedAt,
        ownerDeadline = ownerDeadline,
        closedAt = closedAt,
        closeReason = closeReason,
    )

    private fun view(
        received: List<OfferSummary> = emptyList(),
        sent: List<OfferSummary> = emptyList(),
        agentId: Long = 20,
        listings: Map<Long, com.wutsi.ndopify.listing.dto.ListingSummary> = this.listings,
    ): HomeOffersView = HomeOfferViews.of(
        SearchAgentOffersResponse(received = received, sent = sent),
        listings,
        OfferFixtures.LOCATIONS,
        agentId,
        FORMATTER,
    )

    private fun days(n: Int): Date = Date(OfferFixtures.DECIDED.time + n * 86_400_000L)

    @Test
    fun `the received group is ranked to forward, to follow, then accepted`() {
        val approved = summary(OfferStatus.OWNER_APPROVED, id = 8003, modifiedAt = days(3), listingId = otherListing.id)
        val withOwner = summary(OfferStatus.WITH_OWNER, id = 8004, modifiedAt = days(2), listingId = otherListing.id)
        val withAgent = summary(OfferStatus.WITH_AGENT, id = 8005, modifiedAt = days(1), listingId = otherListing.id)

        val result = view(received = listOf(approved, withOwner, withAgent), agentId = 20)

        assertEquals(listOf(8005L, 8004L, 8003L), result.received.map { it.id })
    }

    @Test
    fun `the sent group is ranked to send, the own signed offer, then accepted, then the rest newest first`() {
        val awaiting = summary(OfferStatus.AWAITING_BUYER, id = 8010, modifiedAt = days(5))
        val withOwner = summary(OfferStatus.WITH_OWNER, id = 8011, modifiedAt = days(4))
        val signedOther = summary(OfferStatus.BUYER_SIGNED, id = 8012, modifiedAt = days(6), listingId = otherListing.id)
        val approved = summary(OfferStatus.OWNER_APPROVED, id = 8013, modifiedAt = days(3))
        val signedOwn = summary(OfferStatus.BUYER_SIGNED, id = 8014, modifiedAt = days(2))
        val draft = summary(OfferStatus.DRAFT, id = 8015, modifiedAt = days(1), buyerSignedAt = null, ownerDecidedAt = null)

        val result = view(sent = listOf(awaiting, withOwner, signedOther, approved, signedOwn, draft))

        assertEquals(listOf(8015L, 8014L, 8013L, 8012L, 8010L, 8011L), result.sent.map { it.id })
    }

    @Test
    fun `only live rows are rendered`() {
        val ended = listOf(
            summary(OfferStatus.BUYER_REFUSED, id = 8020),
            summary(OfferStatus.OWNER_REFUSED, id = 8021),
            summary(OfferStatus.WITHDRAWN, id = 8022),
            summary(OfferStatus.EXPIRED, id = 8023),
            summary(OfferStatus.CLOSED_BY_ACCEPTANCE, id = 8024),
            summary(OfferStatus.OWNER_APPROVED, id = 8025, closedAt = OfferFixtures.CLOSED),
        )

        val result = view(received = ended, sent = ended)

        assertTrue(result.empty)
        assertEquals(0, result.count)
        assertFalse(result.unavailable)
    }

    @Test
    fun `the title carries the number and the compact price, monthly on a rental`() {
        val rental = view(sent = listOf(summary(OfferStatus.DRAFT))).sent.single()
        assertEquals(
            "Offre n° OFF-2026-000042 · " + MandateLabels.price(Money(235_000, "XAF", PeriodicityType.MONTHLY), FORMATTER),
            rental.title,
        )
        assertTrue(rental.title.endsWith(" / mois"))

        val salePrice = Money(240_000_000, "XAF", PeriodicityType.NONE)
        val sale = view(sent = listOf(summary(OfferStatus.DRAFT, price = salePrice, listingType = ListingType.SALE))).sent.single()
        assertEquals("Offre n° OFF-2026-000042 · " + MandateLabels.price(salePrice, FORMATTER), sale.title)
        assertFalse(sale.title.contains("/ mois"))
    }

    @Test
    fun `the received badges are the B-side ones`() {
        val result = view(
            received = listOf(
                summary(OfferStatus.WITH_AGENT, id = 8030, listingId = otherListing.id),
                summary(OfferStatus.WITH_OWNER, id = 8031, listingId = otherListing.id),
                summary(OfferStatus.OWNER_APPROVED, id = 8032, listingId = otherListing.id),
            ),
        )

        assertEquals(MandateRules.Tag("À transmettre", "warning"), result.received[0].tag)
        assertEquals(MandateRules.Tag("Attente du propriétaire", "info"), result.received[1].tag)
        assertEquals(MandateRules.Tag("Acceptée", "success"), result.received[2].tag)
    }

    @Test
    fun `the sent badges keep the existing vocabulary`() {
        val result = view(
            sent = listOf(
                summary(OfferStatus.DRAFT, id = 8040),
                summary(OfferStatus.WITH_AGENT, id = 8041),
                summary(OfferStatus.WITH_OWNER, id = 8042),
                summary(OfferStatus.OWNER_APPROVED, id = 8043),
            ),
        )

        assertEquals(MandateRules.Tag("Brouillon", "neutral"), result.sent.first { it.id == 8040L }.tag)
        assertEquals(MandateRules.Tag("Chez l'agent du bien", "info"), result.sent.first { it.id == 8041L }.tag)
        assertEquals(MandateRules.Tag("Chez le propriétaire", "info"), result.sent.first { it.id == 8042L }.tag)
        assertEquals(MandateRules.Tag("Acceptée", "success"), result.sent.first { it.id == 8043L }.tag)
    }

    @Test
    fun `the received date lines follow the approved home copy`() {
        val result = view(
            received = listOf(
                summary(OfferStatus.WITH_AGENT, id = 8050, listingId = otherListing.id),
                summary(OfferStatus.WITH_OWNER, id = 8051, listingId = otherListing.id),
                summary(OfferStatus.OWNER_APPROVED, id = 8052, listingId = otherListing.id),
            ),
        )

        assertEquals("accord de l'acheteur le " + FORMATTER.date(OfferFixtures.DECIDED), result.received[0].facts)
        assertEquals("réponse attendue avant le " + FORMATTER.date(OfferFixtures.DEADLINE), result.received[1].facts)
        assertEquals(
            "acceptée le " + FORMATTER.date(OfferFixtures.DECIDED) + " · sous offre",
            result.received[2].facts,
        )
    }

    @Test
    fun `the sent date lines follow the approved home copy`() {
        val result = view(
            sent = listOf(
                summary(OfferStatus.DRAFT, id = 8060, buyerSignedAt = null, ownerDecidedAt = null),
                summary(OfferStatus.AWAITING_BUYER, id = 8061),
                summary(OfferStatus.BUYER_SIGNED, id = 8062),
                summary(OfferStatus.BUYER_SIGNED, id = 8063, listingId = otherListing.id),
                summary(OfferStatus.WITH_AGENT, id = 8064),
                summary(OfferStatus.WITH_OWNER, id = 8065),
                summary(OfferStatus.OWNER_APPROVED, id = 8066),
            ),
        )
        val byId = result.sent.associateBy { it.id }

        assertEquals(
            "à envoyer à votre client · brouillon du " + FORMATTER.date(OfferFixtures.CREATED),
            byId[8060L]!!.facts,
        )
        assertEquals("envoyée au client le " + FORMATTER.date(OfferFixtures.DECIDED), byId[8061L]!!.facts)
        assertEquals("accord de l'acheteur le " + FORMATTER.date(OfferFixtures.DECIDED), byId[8062L]!!.facts)
        assertEquals(
            "accord de l'acheteur le " + FORMATTER.date(OfferFixtures.DECIDED) + " · à envoyer à l'agent du bien",
            byId[8063L]!!.facts,
        )
        assertEquals("envoyée à l'agent du bien le " + FORMATTER.date(OfferFixtures.DECIDED), byId[8064L]!!.facts)
        assertEquals(
            "réponse du propriétaire attendue avant le " + FORMATTER.date(OfferFixtures.DEADLINE),
            byId[8065L]!!.facts,
        )
        assertEquals(
            "acceptée le " + FORMATTER.date(OfferFixtures.DECIDED) + " · sous offre",
            byId[8066L]!!.facts,
        )
    }

    @Test
    fun `the context is the buyer, the property type and the neighbourhood`() {
        val card = view(sent = listOf(summary(OfferStatus.DRAFT))).sent.single()

        assertEquals("Sandrine Eboa · Appartement · Bonapriso", card.context)
    }

    @Test
    fun `a missing listing keeps the card and drops the property`() {
        val card = view(
            received = listOf(summary(OfferStatus.WITH_AGENT, listingId = 9999)),
            listings = emptyMap(),
        ).received.single()

        assertEquals("Sandrine Eboa", card.context)
        assertEquals("/offers/8002", card.href)
        assertTrue(card.title.startsWith("Offre n° OFF-2026-000042"))
    }

    @Test
    fun `a blank buyer is worded for the side`() {
        val sent = view(sent = listOf(summary(OfferStatus.DRAFT, customerName = " "))).sent.single()
        val received = view(
            received = listOf(summary(OfferStatus.WITH_AGENT, customerName = "", listingId = otherListing.id)),
        ).received.single()

        assertEquals("Votre client · Appartement · Bonapriso", sent.context)
        assertEquals("Un acheteur · Appartement · Bonapriso", received.context)
    }

    @Test
    fun `the received href uses the listing mandate and the sent href the offer page`() {
        val result = view(
            received = listOf(summary(OfferStatus.WITH_AGENT, id = 8070, listingId = otherListing.id)),
            sent = listOf(summary(OfferStatus.DRAFT, id = 8071)),
        )

        assertEquals("/mandates/302/offers-received/8070", result.received.single().href)
        assertEquals("/offers/8071", result.sent.single().href)
    }

    @Test
    fun `empty and count follow the cards`() {
        assertTrue(view().empty)
        assertEquals(0, view().count)

        val result = view(
            received = listOf(summary(OfferStatus.WITH_AGENT, id = 8080, listingId = otherListing.id)),
            sent = listOf(summary(OfferStatus.DRAFT, id = 8081)),
        )

        assertFalse(result.empty)
        assertEquals(2, result.count)
    }
}

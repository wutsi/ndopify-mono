package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.npc.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.npc.ui.mandate.MandateLabels
import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferFallThroughReason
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
        deadline: Date? = null,
        closedAt: Date? = null,
        closeReason: OfferCloseReason = OfferCloseReason.UNKNOWN,
        fallThroughReason: OfferFallThroughReason = OfferFallThroughReason.UNKNOWN,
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
        deadline = deadline,
        createdAt = createdAt,
        modifiedAt = modifiedAt,
        customerName = customerName,
        buyerSignedAt = buyerSignedAt,
        ownerDecidedAt = ownerDecidedAt,
        ownerDeadline = ownerDeadline,
        closedAt = closedAt,
        closeReason = closeReason,
        fallThroughReason = fallThroughReason,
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
    fun `AC1 - ended offers follow live cards in their group`() {
        val draft = summary(
            OfferStatus.DRAFT,
            id = 8100,
            modifiedAt = days(1),
            buyerSignedAt = null,
            ownerDecidedAt = null,
        )
        val expired = summary(
            OfferStatus.EXPIRED,
            id = 8101,
            modifiedAt = days(2),
            ownerDeadline = null,
            deadline = OfferFixtures.DEADLINE,
        )
        val refused = summary(OfferStatus.BUYER_REFUSED, id = 8102, modifiedAt = days(3))
        val withdrawn = summary(OfferStatus.WITHDRAWN, id = 8103, modifiedAt = days(4))
        val closed = summary(
            OfferStatus.OWNER_APPROVED,
            id = 8104,
            modifiedAt = days(5),
            closedAt = days(5),
            closeReason = OfferCloseReason.DEAL_CLOSED,
        )

        val result = view(sent = listOf(closed, refused, draft, withdrawn, expired))

        assertEquals(listOf(8100L, 8104L, 8103L, 8102L, 8101L), result.sent.map { it.id })
        assertEquals("/offers/8100?back=/%23home-offers-title", result.sent.first().href)
        assertTrue(result.sent.first().title.startsWith("Offre n° OFF-2026-000042 · "))
        assertEquals("Sandrine Eboa · Appartement · Bonapriso", result.sent.first().context)

        val received = view(
            received = listOf(
                summary(
                    OfferStatus.EXPIRED,
                    id = 8110,
                    listingId = otherListing.id,
                    modifiedAt = days(2),
                    ownerDeadline = days(1),
                ),
            ),
        ).received.single()
        assertEquals("/mandates/302/offers-received/8110?back=/%23home-offers-title", received.href)
        assertEquals("Sandrine Eboa · Appartement · Bonapriso", received.context)

        val missing = view(
            received = listOf(
                summary(
                    OfferStatus.EXPIRED,
                    id = 8111,
                    listingId = 9999,
                    modifiedAt = days(2),
                    ownerDeadline = days(1),
                ),
            ),
            listings = emptyMap(),
        ).received.single()
        assertEquals("/offers/8111?back=/%23home-offers-title", missing.href)
        assertEquals("Sandrine Eboa", missing.context)
    }

    @Test
    fun `AC2 - every ended outcome keeps its existing pill and date line on Envoyées`() {
        val buyerRefused = summary(OfferStatus.BUYER_REFUSED, id = 8120, modifiedAt = days(1))
        val expiredBuyer = summary(
            OfferStatus.EXPIRED,
            id = 8121,
            modifiedAt = days(1),
            ownerDeadline = null,
            deadline = days(2),
        )
        val expiredOwner = summary(
            OfferStatus.EXPIRED,
            id = 8122,
            modifiedAt = days(1),
            ownerDeadline = days(2),
            deadline = days(5),
        )
        val ownerRefused = summary(
            OfferStatus.OWNER_REFUSED,
            id = 8123,
            ownerDecidedAt = days(3),
            modifiedAt = days(4),
        )
        val withdrawn = summary(OfferStatus.WITHDRAWN, id = 8124, modifiedAt = days(2))
        val closedByAcceptance = summary(
            OfferStatus.CLOSED_BY_ACCEPTANCE,
            id = 8125,
            closedAt = days(3),
            modifiedAt = days(4),
        )
        val dealClosed = summary(
            OfferStatus.OWNER_APPROVED,
            id = 8126,
            closedAt = days(2),
            modifiedAt = days(1),
            closeReason = OfferCloseReason.DEAL_CLOSED,
        )
        val fallenThrough = summary(
            OfferStatus.OWNER_APPROVED,
            id = 8127,
            closedAt = days(1),
            modifiedAt = days(1),
            closeReason = OfferCloseReason.FALL_THROUGH,
            fallThroughReason = OfferFallThroughReason.PROPERTY_UNAVAILABLE,
        )

        val byId = view(
            sent = listOf(
                buyerRefused,
                expiredBuyer,
                expiredOwner,
                ownerRefused,
                withdrawn,
                closedByAcceptance,
                dealClosed,
                fallenThrough,
            ),
        ).sent.associateBy { it.id }

        assertEquals(OfferRules.tag(OfferStatus.BUYER_REFUSED), byId.getValue(8120).tag)
        assertEquals(MandateRules.Tag("Refusée par votre client", "warning"), byId.getValue(8120).tag)
        assertEquals("refusée le " + FORMATTER.date(days(1)), byId.getValue(8120).facts)

        assertEquals(OfferRules.tag(OfferStatus.EXPIRED), byId.getValue(8121).tag)
        assertEquals("expirée le " + FORMATTER.date(days(2)), byId.getValue(8121).facts)
        assertEquals("expirée le " + FORMATTER.date(days(2)), byId.getValue(8122).facts)

        assertEquals(MandateRules.Tag("Refusée", "warning"), byId.getValue(8123).tag)
        assertEquals("refusée le " + FORMATTER.date(days(3)), byId.getValue(8123).facts)

        assertEquals(MandateRules.Tag("Retirée", "neutral"), byId.getValue(8124).tag)
        assertEquals("retirée le " + FORMATTER.date(days(2)), byId.getValue(8124).facts)

        assertEquals(MandateRules.Tag("Refusée", "neutral"), byId.getValue(8125).tag)
        assertEquals("fermée le " + FORMATTER.date(days(3)), byId.getValue(8125).facts)

        assertEquals(MandateRules.Tag("Clôturée", "success"), byId.getValue(8126).tag)
        assertEquals("clôturée le " + FORMATTER.date(days(2)), byId.getValue(8126).facts)

        assertEquals(MandateRules.Tag("Annulée", "error"), byId.getValue(8127).tag)
        assertEquals("Sans suite le " + FORMATTER.date(days(1)), byId.getValue(8127).facts)
    }

    @Test
    fun `AC2 - every ended outcome keeps its existing pill and date line on Reçues`() {
        val expired = summary(
            OfferStatus.EXPIRED,
            id = 8130,
            listingId = otherListing.id,
            modifiedAt = days(1),
            ownerDeadline = days(2),
            deadline = days(5),
        )
        val ownerRefused = summary(
            OfferStatus.OWNER_REFUSED,
            id = 8131,
            listingId = otherListing.id,
            ownerDecidedAt = days(3),
            modifiedAt = days(4),
        )
        val closedOther = summary(
            OfferStatus.CLOSED_BY_ACCEPTANCE,
            id = 8132,
            listingId = otherListing.id,
            closedAt = days(2),
            modifiedAt = days(4),
            closeReason = OfferCloseReason.OTHER_OFFER_ACCEPTED,
        )
        val closedByBuyer = summary(
            OfferStatus.CLOSED_BY_ACCEPTANCE,
            id = 8133,
            listingId = otherListing.id,
            closedAt = days(2),
            modifiedAt = days(4),
            closeReason = OfferCloseReason.BUYER_ACCEPTED_OTHER_OFFER,
        )
        val dealClosed = summary(
            OfferStatus.OWNER_APPROVED,
            id = 8134,
            listingId = otherListing.id,
            closedAt = days(2),
            modifiedAt = days(1),
            closeReason = OfferCloseReason.DEAL_CLOSED,
        )
        val fallenThrough = summary(
            OfferStatus.OWNER_APPROVED,
            id = 8135,
            listingId = otherListing.id,
            closedAt = days(1),
            modifiedAt = days(1),
            closeReason = OfferCloseReason.FALL_THROUGH,
            fallThroughReason = OfferFallThroughReason.FINANCING_DECLINED,
        )

        val byId = view(
            received = listOf(expired, ownerRefused, closedOther, closedByBuyer, dealClosed, fallenThrough),
        ).received.associateBy { it.id }

        assertEquals(MandateRules.Tag("Expirée", "warning"), byId.getValue(8130).tag)
        assertEquals("expirée le " + FORMATTER.date(days(2)), byId.getValue(8130).facts)

        assertEquals(MandateRules.Tag("Refusée", "neutral"), byId.getValue(8131).tag)
        assertEquals("refus le " + FORMATTER.date(days(3)), byId.getValue(8131).facts)

        assertEquals(MandateRules.Tag("Refusée", "neutral"), byId.getValue(8132).tag)
        assertEquals(
            "fermée par l'acceptation d'une autre offre · fermée le " + FORMATTER.date(days(2)),
            byId.getValue(8132).facts,
        )
        assertEquals(MandateRules.Tag("Refusée", "neutral"), byId.getValue(8133).tag)
        assertEquals(
            "votre client a accepté une autre offre · fermée le " + FORMATTER.date(days(2)),
            byId.getValue(8133).facts,
        )

        assertEquals(MandateRules.Tag("Clôturée", "success"), byId.getValue(8134).tag)
        assertEquals("clôturée le " + FORMATTER.date(days(2)), byId.getValue(8134).facts)

        assertEquals(MandateRules.Tag("Annulée", "error"), byId.getValue(8135).tag)
        assertEquals(
            "sans suite le " + FORMATTER.date(days(1)) + " · " +
                OfferRules.fallThroughLabel(OfferFallThroughReason.FINANCING_DECLINED),
            byId.getValue(8135).facts,
        )

        val ignored = view(
            received = listOf(
                summary(OfferStatus.BUYER_REFUSED, id = 8140, listingId = otherListing.id),
                summary(OfferStatus.WITHDRAWN, id = 8141, listingId = otherListing.id),
                summary(
                    OfferStatus.EXPIRED,
                    id = 8142,
                    listingId = otherListing.id,
                    ownerDeadline = null,
                    deadline = days(1),
                ),
            ),
        )
        assertTrue(ignored.empty)
        assertEquals(0, ignored.count)
        assertFalse(ignored.unavailable)
    }

    @Test
    fun `AC3 - live cards keep their existing order ahead of ended cards`() {
        val receivedLive = listOf(
            summary(OfferStatus.WITH_AGENT, id = 8150, listingId = otherListing.id, modifiedAt = days(1)),
            summary(OfferStatus.WITH_OWNER, id = 8151, listingId = otherListing.id, modifiedAt = days(2)),
            summary(OfferStatus.OWNER_APPROVED, id = 8152, listingId = otherListing.id, modifiedAt = days(3)),
        )
        val receivedEnded = listOf(
            summary(
                OfferStatus.EXPIRED,
                id = 8153,
                listingId = otherListing.id,
                modifiedAt = days(10),
                ownerDeadline = days(1),
            ),
            summary(OfferStatus.OWNER_REFUSED, id = 8154, listingId = otherListing.id, modifiedAt = days(10)),
        )
        assertEquals(
            listOf(8150L, 8151L, 8152L, 8154L, 8153L),
            view(received = receivedEnded + receivedLive).received.map { it.id },
        )

        val sentLive = listOf(
            summary(
                OfferStatus.DRAFT,
                id = 8160,
                modifiedAt = days(1),
                buyerSignedAt = null,
                ownerDecidedAt = null,
            ),
            summary(OfferStatus.BUYER_SIGNED, id = 8161, modifiedAt = days(1)),
            summary(OfferStatus.OWNER_APPROVED, id = 8162, modifiedAt = days(1)),
            summary(OfferStatus.BUYER_SIGNED, id = 8163, listingId = otherListing.id, modifiedAt = days(2)),
            summary(OfferStatus.AWAITING_BUYER, id = 8164, modifiedAt = days(5)),
            summary(OfferStatus.WITH_AGENT, id = 8165, modifiedAt = days(4)),
            summary(OfferStatus.WITH_OWNER, id = 8166, modifiedAt = days(3)),
        )
        val sentEnded = listOf(
            summary(
                OfferStatus.EXPIRED,
                id = 8167,
                modifiedAt = days(10),
                ownerDeadline = null,
                deadline = days(9),
            ),
            summary(OfferStatus.BUYER_REFUSED, id = 8168, modifiedAt = days(9)),
        )
        assertEquals(
            listOf(8160L, 8161L, 8162L, 8164L, 8165L, 8166L, 8163L, 8167L, 8168L),
            view(sent = sentEnded + sentLive).sent.map { it.id },
        )
    }

    @Test
    fun `AC8 - the ended date lines use the tenant formatter`() {
        val deadline = OfferFixtures.DEADLINE
        val card = view(
            sent = listOf(
                summary(
                    OfferStatus.EXPIRED,
                    id = 8170,
                    modifiedAt = days(1),
                    ownerDeadline = null,
                    deadline = deadline,
                ),
            ),
        ).sent.single()

        assertEquals("expirée le " + FORMATTER.date(deadline), card.facts)
        assertEquals(
            "Offre n° OFF-2026-000042 · " +
                MandateLabels.price(Money(235_000, "XAF", PeriodicityType.MONTHLY), FORMATTER),
            card.title,
        )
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
        assertEquals("/offers/8002?back=/%23home-offers-title", card.href)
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
    fun `AC2 - the home's sent offer card returns to the home's Offres section`() {
        val sent = view(sent = listOf(summary(OfferStatus.DRAFT, id = 8100))).sent.single()
        val missing = view(
            received = listOf(summary(OfferStatus.WITH_AGENT, id = 8111, listingId = 9999)),
            listings = emptyMap(),
        ).received.single()

        assertEquals("/offers/8100?back=/%23home-offers-title", sent.href)
        assertEquals("/offers/8111?back=/%23home-offers-title", missing.href)
    }

    @Test
    fun `AC3 - the home's received offer card returns to the home's Offres section`() {
        val received = view(
            received = listOf(summary(OfferStatus.WITH_AGENT, id = 8110, listingId = otherListing.id)),
        ).received.single()

        assertEquals("/mandates/302/offers-received/8110?back=/%23home-offers-title", received.href)
    }

    @Test
    fun `the received href uses the listing mandate and the sent href the offer page`() {
        val result = view(
            received = listOf(summary(OfferStatus.WITH_AGENT, id = 8070, listingId = otherListing.id)),
            sent = listOf(summary(OfferStatus.DRAFT, id = 8071)),
        )

        assertEquals("/mandates/302/offers-received/8070?back=/%23home-offers-title", result.received.single().href)
        assertEquals("/offers/8071?back=/%23home-offers-title", result.sent.single().href)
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

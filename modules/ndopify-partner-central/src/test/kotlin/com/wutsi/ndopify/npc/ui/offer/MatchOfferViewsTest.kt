package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.npc.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.RENTAL_SUMMARY
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.SALE_SUMMARY
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferStatus
import org.junit.jupiter.api.Test
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MatchOfferViewsTest {
    @Test
    fun `an offer maps by its match to its linked number and badge`() {
        val cards = MatchOfferViews.byMatch(listOf(RENTAL_SUMMARY, SALE_SUMMARY), FORMATTER)

        assertEquals(
            MatchOfferCardView(
                offerId = 8002,
                number = "OFF-2026-000042",
                href = "/offers/8002",
                tag = MandateRules.Tag("Brouillon", "neutral"),
                status = OfferStatus.DRAFT,
                price = "235K\u00A0FCFA / mois",
                date = "modifiée le 09 déc. 2026",
                open = true,
            ),
            cards[9008L],
        )
        assertEquals("/offers/8001", cards[9007L]?.href)
    }

    @Test
    fun `AC2 - a match's offer line returns to its mandate`() {
        val cards = MatchOfferViews.byMatch(
            listOf(RENTAL_SUMMARY, SALE_SUMMARY),
            FORMATTER,
            back = "/mandates/204#matches-title",
        )

        assertEquals("/offers/8001?back=/mandates/204%23matches-title", cards[9007L]?.href)
        assertEquals("/offers/8002?back=/mandates/204%23matches-title", cards[9008L]?.href)
        assertEquals("/offers/8001", MatchOfferViews.byMatch(listOf(SALE_SUMMARY), FORMATTER)[9007L]?.href)
    }

    @Test
    fun `a match with no offer is absent`() {
        val cards = MatchOfferViews.byMatch(listOf(RENTAL_SUMMARY), FORMATTER)

        assertNull(cards[9007L])
        assertEquals(setOf(9008L), cards.keys)
    }

    @Test
    fun `no offer is an empty map`() {
        assertEquals(emptyMap(), MatchOfferViews.byMatch(emptyList(), FORMATTER))
    }

    @Test
    fun `a match keeps its newest offer`() {
        val refused = RENTAL_SUMMARY.copy(
            id = 8000,
            number = "OFF-2026-000040",
            status = OfferStatus.BUYER_REFUSED,
            createdAt = Date(RENTAL_SUMMARY.createdAt.time - 86_400_000),
        )
        val awaiting = RENTAL_SUMMARY.copy(status = OfferStatus.AWAITING_BUYER)

        listOf(listOf(refused, awaiting), listOf(awaiting, refused)).forEach { offers ->
            val card = MatchOfferViews.byMatch(offers, FORMATTER)[9008L]!!
            assertEquals("OFF-2026-000042", card.number)
            assertEquals(MandateRules.Tag("Attente client", "neutral"), card.tag)
            assertTrue(card.open)
        }
    }

    @Test
    fun `a closed offer keeps its number and badge and reopens the action`() {
        listOf(OfferStatus.BUYER_REFUSED, OfferStatus.WITHDRAWN, OfferStatus.EXPIRED).forEach { status ->
            val card = MatchOfferViews.byMatch(listOf(RENTAL_SUMMARY.copy(status = status)), FORMATTER)[9008L]!!
            assertEquals("OFF-2026-000042", card.number, status.name)
            assertEquals(OfferRules.tag(status), card.tag, status.name)
            assertFalse(card.open, status.name)
        }
    }

    @Test
    fun `an awaiting or signed offer stays open`() {
        listOf(OfferStatus.AWAITING_BUYER, OfferStatus.BUYER_SIGNED).forEach { status ->
            assertTrue(MatchOfferViews.byMatch(listOf(RENTAL_SUMMARY.copy(status = status)), FORMATTER)[9008L]!!.open)
        }
    }

    // #516: the owner's refusal may be offered again, its acceptance and a competing closure may not.

    @Test
    fun `only the owner's refusal reopens Faire une offre`() {
        val refused = MatchOfferViews.byMatch(
            listOf(RENTAL_SUMMARY.copy(status = OfferStatus.OWNER_REFUSED)),
            FORMATTER,
        )[9008L]!!
        assertEquals(MandateRules.Tag("Refusée", "warning"), refused.tag)
        assertFalse(refused.open)
        assertTrue(refused.reofferable)

        listOf(OfferStatus.OWNER_APPROVED, OfferStatus.CLOSED_BY_ACCEPTANCE).forEach { status ->
            val card = MatchOfferViews.byMatch(listOf(RENTAL_SUMMARY.copy(status = status)), FORMATTER)[9008L]!!
            assertFalse(card.open, status.name)
            assertFalse(card.reofferable, status.name)
        }
    }

    // #519: an accepted deal that fell through frees the match again.

    @Test
    fun `the fallen-through card reads Annulee and offers a new offer`() {
        val card = MatchOfferViews.byMatch(
            listOf(
                RENTAL_SUMMARY.copy(
                    status = OfferStatus.OWNER_APPROVED,
                    closedAt = Date(),
                    closeReason = OfferCloseReason.FALL_THROUGH,
                ),
            ),
            FORMATTER,
        )[9008L]!!

        assertEquals(MandateRules.Tag("Annulée", "error"), card.tag)
        assertFalse(card.open)
        assertTrue(card.reofferable)
    }

    @Test
    fun `an open offer still holds the property`() {
        val card = MatchOfferViews.byMatch(listOf(RENTAL_SUMMARY.copy(status = OfferStatus.WITH_OWNER)), FORMATTER)[9008L]!!

        assertTrue(card.open)
        assertFalse(card.reofferable)
    }

    @Test
    fun `a mandate under offer offers nothing again`() {
        val card = MatchOfferViews.byMatch(
            listOf(RENTAL_SUMMARY.copy(status = OfferStatus.OWNER_REFUSED)),
            FORMATTER,
            reoffer = false,
        )[9008L]!!

        assertFalse(card.reofferable)
    }

    // #557: the card's one line — the offer's number, compact price, relevant date and badge.

    @Test
    fun `the card carries the number, compact price, relevant date and badge`() {
        val card = MatchOfferViews.byMatch(
            listOf(
                OfferFixtures.RENTAL_SUMMARY.copy(
                    status = OfferStatus.OWNER_APPROVED,
                    ownerDecidedAt = OfferFixtures.DECIDED,
                ),
            ),
            FORMATTER,
        )[9008L]!!

        assertEquals("OFF-2026-000042", card.number)
        assertEquals("/offers/8002", card.href)
        assertEquals("235K\u00A0FCFA / mois", card.price)
        assertEquals("accord du propriétaire le 10 déc. 2026", card.date)
        assertEquals(OfferStatus.OWNER_APPROVED, card.status)
        assertFalse(card.open)
        assertFalse(card.reofferable)
    }

    @Test
    fun `AC1 - a stayed offer carries its ended date and closed-listing CTA flag`() {
        listOf(OfferStatus.BUYER_REFUSED, OfferStatus.OWNER_REFUSED, OfferStatus.EXPIRED).forEach { status ->
            val card = MatchOfferViews.byMatch(listOf(RENTAL_SUMMARY.copy(status = status)), FORMATTER)[9008L]!!
            assertTrue(card.endedAt != null, status.name)
            assertTrue(card.reofferableOnClosedListing, status.name)
        }
        listOf(OfferStatus.WITHDRAWN, OfferStatus.CLOSED_BY_ACCEPTANCE, OfferStatus.OWNER_APPROVED).forEach { status ->
            val card = MatchOfferViews.byMatch(listOf(RENTAL_SUMMARY.copy(status = status)), FORMATTER)[9008L]!!
            assertFalse(card.reofferableOnClosedListing, status.name)
        }
        listOf(OfferStatus.BUYER_REFUSED, OfferStatus.OWNER_REFUSED, OfferStatus.EXPIRED).forEach { status ->
            val card = MatchOfferViews.byMatch(
                listOf(RENTAL_SUMMARY.copy(status = status)),
                FORMATTER,
                reoffer = false,
            )[9008L]!!
            assertFalse(card.reofferableOnClosedListing, status.name)
        }
    }

    @Test
    fun `a sale's price has no monthly suffix`() {
        assertEquals(
            "240M\u00A0FCFA",
            MatchOfferViews.byMatch(listOf(OfferFixtures.SALE_SUMMARY), FORMATTER)[9007L]!!.price,
        )
    }
}

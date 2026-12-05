package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.RENTAL_SUMMARY
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.SALE_SUMMARY
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MatchOfferViewsTest {
    @Test
    fun `an offer maps by its match to its linked number and badge`() {
        val cards = MatchOfferViews.byMatch(listOf(RENTAL_SUMMARY, SALE_SUMMARY))

        assertEquals(
            MatchOfferCardView(
                offerId = 8002,
                number = "OFF-2026-000042",
                href = "/offers/8002",
                tag = MandateRules.Tag("Brouillon", "neutral"),
            ),
            cards[9008L],
        )
        assertEquals("/offers/8001", cards[9007L]?.href)
    }

    @Test
    fun `a match with no offer is absent`() {
        val cards = MatchOfferViews.byMatch(listOf(RENTAL_SUMMARY))

        assertNull(cards[9007L])
        assertEquals(setOf(9008L), cards.keys)
    }

    @Test
    fun `no offer is an empty map`() {
        assertEquals(emptyMap(), MatchOfferViews.byMatch(emptyList()))
    }
}

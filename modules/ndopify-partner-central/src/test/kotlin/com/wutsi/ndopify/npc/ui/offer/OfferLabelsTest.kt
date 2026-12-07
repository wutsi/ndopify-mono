package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.npc.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferStatus
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class OfferLabelsTest {
    @Test
    fun `each status words its date`() {
        val dates = mapOf(
            OfferStatus.DRAFT to "modifiée le 09 déc. 2026",
            OfferStatus.AWAITING_BUYER to "à signer avant le 16 déc. 2026",
            OfferStatus.BUYER_SIGNED to "signée le 09 déc. 2026",
            OfferStatus.BUYER_REFUSED to "refusée le 09 déc. 2026",
            OfferStatus.WITHDRAWN to "retirée le 09 déc. 2026",
            OfferStatus.EXPIRED to "non signée avant le 16 déc. 2026",
            OfferStatus.WITH_AGENT to "envoyée à l'agent du bien le 09 déc. 2026",
            OfferStatus.WITH_OWNER to "modifiée le 09 déc. 2026",
            OfferStatus.OWNER_APPROVED to "accord du propriétaire le 10 déc. 2026",
            OfferStatus.OWNER_REFUSED to "refusée le 10 déc. 2026",
            OfferStatus.CLOSED_BY_ACCEPTANCE to "fermée le 10 déc. 2026",
        )
        dates.forEach { (status, expected) ->
            val offer = OfferFixtures.RENTAL_SUMMARY.copy(
                status = status,
                deadline = OfferFixtures.DEADLINE,
                ownerDecidedAt = OfferFixtures.DECIDED,
                closedAt = OfferFixtures.DECIDED,
            )
            assertEquals(expected, OfferLabels.date(offer, FORMATTER), status.name)
        }
    }

    @Test
    fun `a fallen-through offer reads its declaration date`() {
        val offer = OfferFixtures.RENTAL_SUMMARY.copy(
            status = OfferStatus.OWNER_APPROVED,
            closedAt = OfferFixtures.DECIDED,
            closeReason = OfferCloseReason.FALL_THROUGH,
        )

        assertEquals("Sans suite le 10 déc. 2026", OfferLabels.date(offer, FORMATTER))
    }

    @Test
    fun `an offer expired at the owner's reads its last change, not the buyer's deadline`() {
        val offer = OfferFixtures.RENTAL_SUMMARY.copy(
            status = OfferStatus.EXPIRED,
            deadline = OfferFixtures.DEADLINE,
            ownerDeadline = OfferFixtures.DEADLINE,
        )

        assertEquals("modifiée le 09 déc. 2026", OfferLabels.date(offer, FORMATTER))
    }

    @Test
    fun `the price is the offer's compact amount, monthly on a rental`() {
        assertEquals("235K\u00A0FCFA / mois", OfferLabels.price(OfferFixtures.RENTAL_SUMMARY, FORMATTER))
        assertEquals("240M\u00A0FCFA", OfferLabels.price(OfferFixtures.SALE_SUMMARY, FORMATTER))
    }
}

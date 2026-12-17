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
    fun `AC2 - endedAt returns each ended outcome's ending date`() {
        val base = OfferFixtures.RENTAL_SUMMARY
        assertEquals(1_000L, OfferLabels.endedAt(base.copy(status = OfferStatus.EXPIRED, ownerDeadline = java.util.Date(1_000L), deadline = java.util.Date(500L))))
        assertEquals(2_000L, OfferLabels.endedAt(base.copy(status = OfferStatus.EXPIRED, ownerDeadline = null, deadline = java.util.Date(2_000L))))
        assertEquals(3_000L, OfferLabels.endedAt(base.copy(status = OfferStatus.BUYER_REFUSED, modifiedAt = java.util.Date(3_000L))))
        assertEquals(4_000L, OfferLabels.endedAt(base.copy(status = OfferStatus.WITHDRAWN, modifiedAt = java.util.Date(4_000L))))
        assertEquals(5_000L, OfferLabels.endedAt(base.copy(status = OfferStatus.OWNER_REFUSED, closedAt = java.util.Date(5_000L))))
        assertEquals(6_000L, OfferLabels.endedAt(base.copy(status = OfferStatus.CLOSED_BY_ACCEPTANCE, closedAt = java.util.Date(6_000L))))
        assertEquals(7_000L, OfferLabels.endedAt(base.copy(status = OfferStatus.OWNER_APPROVED, closedAt = java.util.Date(7_000L))))
        assertEquals(null, OfferLabels.endedAt(base.copy(status = OfferStatus.OWNER_APPROVED, closedAt = null)))
        listOf(
            OfferStatus.DRAFT,
            OfferStatus.AWAITING_BUYER,
            OfferStatus.BUYER_SIGNED,
            OfferStatus.WITH_AGENT,
            OfferStatus.WITH_OWNER,
        ).forEach { status ->
            assertEquals(null, OfferLabels.endedAt(base.copy(status = status)), status.name)
        }
    }

    @Test
    fun `AC1 - reofferableOnClosedListing is refused or expired only`() {
        listOf(OfferStatus.BUYER_REFUSED, OfferStatus.OWNER_REFUSED, OfferStatus.EXPIRED).forEach { status ->
            assertEquals(true, OfferLabels.reofferableOnClosedListing(status), status.name)
        }
        listOf(
            OfferStatus.WITHDRAWN,
            OfferStatus.CLOSED_BY_ACCEPTANCE,
            OfferStatus.OWNER_APPROVED,
            OfferStatus.AWAITING_BUYER,
            OfferStatus.WITH_OWNER,
            OfferStatus.DRAFT,
        ).forEach { status ->
            assertEquals(false, OfferLabels.reofferableOnClosedListing(status), status.name)
        }
    }

    @Test
    fun `the price is the offer's compact amount, monthly on a rental`() {
        assertEquals("235K\u00A0FCFA / mois", OfferLabels.price(OfferFixtures.RENTAL_SUMMARY, FORMATTER))
        assertEquals("240M\u00A0FCFA", OfferLabels.price(OfferFixtures.SALE_SUMMARY, FORMATTER))
    }
}

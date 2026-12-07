package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.npc.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.npc.ui.mandate.MandateLabels
import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import com.wutsi.ndopify.npc.ui.match.MatchFixtures.MANDATE
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.CREATED
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.DEADLINE
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.DECIDED
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.LOCATIONS
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.RENTAL_LISTING_SUMMARY
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.RENTAL_SUMMARY
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.SALE_LISTING_SUMMARY
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.SALE_SUMMARY
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.SENT
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferFallThroughReason
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.OfferSummary
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MandateOfferViewsTest {
    private val listings = listOf(RENTAL_LISTING_SUMMARY, SALE_LISTING_SUMMARY).associateBy { it.id }

    @Test
    fun `the thread lists the offers newest first`() {
        val section = MandateOfferViews.section(
            MANDATE,
            listOf(SALE_SUMMARY, RENTAL_SUMMARY),
            listings,
            LOCATIONS,
            FORMATTER,
        )

        assertFalse(section.unavailable)
        assertEquals(listOf(8002L, 8001L), section.rows.map { it.id })
        val row = section.rows.first()
        assertEquals("OFF-2026-000042", row.number)
        assertEquals(MandateLabels.price(RENTAL_SUMMARY.price, FORMATTER), row.price)
        assertEquals(MandateRules.Tag("Brouillon", "neutral"), row.tag)
        assertEquals("Créée le ${FORMATTER.date(CREATED)} · à finir ou à supprimer", row.dateLine)
        assertEquals("Appartement · 2 chambres", row.title)
        assertEquals("Bonapriso, Douala", row.place)
        assertEquals(3012L, row.listingId)
    }

    @Test
    fun `offers null is unavailable`() {
        val section = MandateOfferViews.section(MANDATE, null, listings, LOCATIONS, FORMATTER)

        assertTrue(section.unavailable)
        assertTrue(section.rows.isEmpty())
    }

    @Test
    fun `an empty thread is not unavailable`() {
        val section = MandateOfferViews.section(MANDATE, emptyList(), listings, LOCATIONS, FORMATTER)

        assertFalse(section.unavailable)
        assertTrue(section.rows.isEmpty())
    }

    @Test
    fun `a missing listing leaves its title and place out`() {
        val section = MandateOfferViews.section(MANDATE, listOf(RENTAL_SUMMARY), emptyMap(), LOCATIONS, FORMATTER)

        val row = section.rows.single()
        assertNull(row.title)
        assertNull(row.place)
        assertEquals(3012L, row.listingId)
    }

    // #515: each sent state's badge and date line; a deadline is a date only.

    private fun row(status: OfferStatus, modifiedAt: java.util.Date = DECIDED) =
        MandateOfferViews.section(
            MANDATE,
            listOf(RENTAL_SUMMARY.copy(status = status, deadline = DEADLINE, modifiedAt = modifiedAt)),
            listings,
            LOCATIONS,
            FORMATTER,
        ).rows.single()

    @Test
    fun `an awaiting offer reads its send date and its deadline`() {
        val row = row(OfferStatus.AWAITING_BUYER, modifiedAt = SENT)

        assertEquals(MandateRules.Tag("Attente client", "neutral"), row.tag)
        assertEquals(
            "Envoyée le ${FORMATTER.date(SENT)} · à signer avant le ${FORMATTER.date(DEADLINE)}",
            row.dateLine,
        )
    }

    @Test
    fun `a signed, refused, withdrawn or expired offer reads its date`() {
        assertEquals(MandateRules.Tag("À transmettre", "warning"), row(OfferStatus.BUYER_SIGNED).tag)
        assertEquals("Signée le ${FORMATTER.date(DECIDED)}", row(OfferStatus.BUYER_SIGNED).dateLine)
        assertEquals(MandateRules.Tag("Refusée par votre client", "warning"), row(OfferStatus.BUYER_REFUSED).tag)
        assertEquals("Refusée le ${FORMATTER.date(DECIDED)}", row(OfferStatus.BUYER_REFUSED).dateLine)
        assertEquals(MandateRules.Tag("Retirée", "neutral"), row(OfferStatus.WITHDRAWN).tag)
        assertEquals("Retirée le ${FORMATTER.date(DECIDED)}", row(OfferStatus.WITHDRAWN).dateLine)
        assertEquals(MandateRules.Tag("Expirée", "warning"), row(OfferStatus.EXPIRED).tag)
        assertEquals("Non signée avant le ${FORMATTER.date(DEADLINE)}", row(OfferStatus.EXPIRED).dateLine)
    }

    // #518: the owner's side is told apart from the buyer's by its deadline, never a second status.
    @Test
    fun `the owner's rows read the owner deadline`() {
        assertEquals(
            "Transmise au propriétaire le ${FORMATTER.date(SENT)} · réponse attendue avant le " +
                FORMATTER.date(DEADLINE),
            summaryRow(RENTAL_SUMMARY.copy(status = OfferStatus.WITH_OWNER, ownerDeadline = DEADLINE)).dateLine,
        )
        assertEquals(
            "Délai dépassé le ${FORMATTER.date(DEADLINE)}",
            summaryRow(RENTAL_SUMMARY.copy(status = OfferStatus.EXPIRED, ownerDeadline = DEADLINE)).dateLine,
        )
        assertEquals(
            "Non signée avant le ${FORMATTER.date(DEADLINE)}",
            summaryRow(RENTAL_SUMMARY.copy(status = OfferStatus.EXPIRED, deadline = DEADLINE)).dateLine,
        )
    }

    // #516: the handoff, the owner's answer and a closure read their step, at the summary's own date for that step.
    @Test
    fun `a handed-off, answered or closed offer reads its step and date`() {
        assertEquals(
            "Envoyée à l'agent du bien le ${FORMATTER.date(DECIDED)}",
            row(OfferStatus.WITH_AGENT).dateLine,
        )
        assertEquals(
            "Transmise au propriétaire le ${FORMATTER.date(DECIDED)} · réponse attendue",
            row(OfferStatus.WITH_OWNER).dateLine,
        )
        assertEquals(
            "Accord du propriétaire le ${FORMATTER.date(DECIDED)}",
            summaryRow(RENTAL_SUMMARY.copy(status = OfferStatus.OWNER_APPROVED, ownerDecidedAt = DECIDED, modifiedAt = SENT)).dateLine,
        )
        assertEquals(
            "Refusée le ${FORMATTER.date(DECIDED)}",
            summaryRow(RENTAL_SUMMARY.copy(status = OfferStatus.OWNER_REFUSED, ownerDecidedAt = DECIDED, modifiedAt = SENT)).dateLine,
        )
        assertEquals(
            "Votre client a accepté une autre offre · fermée le ${FORMATTER.date(DECIDED)}",
            summaryRow(
                RENTAL_SUMMARY.copy(
                    status = OfferStatus.CLOSED_BY_ACCEPTANCE,
                    closeReason = OfferCloseReason.BUYER_ACCEPTED_OTHER_OFFER,
                    closedAt = DECIDED,
                    modifiedAt = SENT,
                ),
            ).dateLine,
        )
        assertEquals(
            "Une autre offre a été acceptée · fermée le ${FORMATTER.date(DECIDED)}",
            summaryRow(
                RENTAL_SUMMARY.copy(
                    status = OfferStatus.CLOSED_BY_ACCEPTANCE,
                    closeReason = OfferCloseReason.OTHER_OFFER_ACCEPTED,
                    closedAt = DECIDED,
                    modifiedAt = SENT,
                ),
            ).dateLine,
        )
    }

    // #519: the accepted deal fell through.
    @Test
    fun `the thread reads Sans suite with its date and reason`() {
        val row = summaryRow(
            RENTAL_SUMMARY.copy(
                status = OfferStatus.OWNER_APPROVED,
                closedAt = DECIDED,
                closeReason = OfferCloseReason.FALL_THROUGH,
                fallThroughReason = OfferFallThroughReason.FINANCING_DECLINED,
                modifiedAt = SENT,
            ),
        )

        assertEquals(MandateRules.Tag("Sans suite", "warning"), row.tag)
        assertEquals(
            "Sans suite le ${FORMATTER.date(DECIDED)} · Financement de l'acheteur refusé",
            row.dateLine,
        )
    }

    private fun summaryRow(summary: OfferSummary) = MandateOfferViews.section(
        MANDATE,
        listOf(summary),
        listings,
        LOCATIONS,
        FORMATTER,
    ).rows.single()
}

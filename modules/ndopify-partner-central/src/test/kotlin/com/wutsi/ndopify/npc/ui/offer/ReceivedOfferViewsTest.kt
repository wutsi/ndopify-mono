package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.MandateType
import com.wutsi.ndopify.npc.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.npc.ui.agent.AgentCardView
import com.wutsi.ndopify.npc.ui.mandate.MandateLabels
import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.LOCATIONS
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.RENTAL
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.RENTAL_SUMMARY
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.SIGNATURE
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.SIGNED_OFFER
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferFallThroughReason
import com.wutsi.ndopify.offer.dto.OfferRefusalReason
import com.wutsi.ndopify.offer.dto.OfferSignature
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import org.junit.jupiter.api.Test
import java.util.Date
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReceivedOfferViewsTest {
    private companion object {
        /** Not the buyer's hash: a view reusing the first signature's hash for every block would fail. */
        const val OWNER_HASH = "3f9c2e7a1b4d8f60c5e9a2d7b1f84c0e6a3d9f2b7c1e5a8d4f0b6c3e9a2d7f51"
    }

    private val mandate: Mandate = com.wutsi.ndopify.npc.ui.mandate.MandateCardsTest.Companion.MANDATE.copy(
        id = 203,
        mandateType = MandateType.LISTING,
        listingType = com.wutsi.ndopify.listing.dto.ListingType.RENTAL,
        status = MandateStatus.APPROVED,
    )
    private val listing = RENTAL.copy(id = 3012, mandateId = 203)

    private val withAgent = SIGNED_OFFER.copy(
        status = OfferStatus.WITH_AGENT,
        customerName = "Ariane Tchouta",
        forwardedAt = OfferFixtures.DECIDED,
        modifiedAt = OfferFixtures.DECIDED,
    )
    private val ownerSignature = OfferFixtures.OWNER_SIGNATURE.copy(signatureHash = OWNER_HASH)
    private val ownerApproved = withAgent.copy(
        status = OfferStatus.OWNER_APPROVED,
        transmittedAt = OfferFixtures.DECIDED,
        signatures = listOf(SIGNATURE, ownerSignature),
    )
    private val ownerRefused = withAgent.copy(
        status = OfferStatus.OWNER_REFUSED,
        transmittedAt = OfferFixtures.DECIDED,
        closedAt = OfferFixtures.DECIDED,
        signatures = listOf(
            SIGNATURE,
            OfferSignature(
                role = OfferSignatureRole.OWNER,
                decision = OfferSignatureDecision.REFUSED,
                legalName = "Rodrigue Essomba",
                decidedAt = OfferFixtures.DECIDED,
                reason = OfferRefusalReason.TERMS,
                comment = "Je veux un bail de 2 ans minimum.",
                relayed = true,
                relayedBy = "Marlyse Tchana",
            ),
        ),
    )

    private val sellerAgent = AgentCardView(
        id = 30, name = "Marlyse Tchana", initials = "MT", photoUrl = null,
        whatsappUrl = "https://wa.me/237677123456", profileUrl = "/agent?id=30",
    )
    private val buyerAgent = AgentCardView(
        id = 20, name = "Serge Ngono", initials = "SN", photoUrl = null,
        whatsappUrl = "https://wa.me/237670000001", profileUrl = "/agent?id=20",
    )

    private fun view(
        offer: com.wutsi.ndopify.offer.dto.Offer,
        actor: Boolean = true,
        readOnly: Boolean = false,
    ) = ReceivedOfferViews.of(
        offer, listing, LOCATIONS, FORMATTER, actor,
        sellerAgent = sellerAgent, buyerAgent = buyerAgent, agentId = 30, readOnly = readOnly,
    )

    private fun summary(
        status: OfferStatus,
        id: Long = 8010,
        modifiedAt: Date = OfferFixtures.DECIDED,
        customerName: String = "Ariane Tchouta",
        closeReason: OfferCloseReason = OfferCloseReason.UNKNOWN,
    ) = RENTAL_SUMMARY.copy(
        id = id,
        mandateId = 204,
        listingId = 3012,
        status = status,
        customerName = customerName,
        buyerSignedAt = OfferFixtures.DECIDED,
        ownerDecision = when (status) {
            OfferStatus.OWNER_APPROVED -> OfferSignatureDecision.SIGNED
            OfferStatus.OWNER_REFUSED -> OfferSignatureDecision.REFUSED
            else -> OfferSignatureDecision.UNKNOWN
        },
        ownerDecidedAt = if (status == OfferStatus.OWNER_APPROVED || status == OfferStatus.OWNER_REFUSED) {
            OfferFixtures.DECIDED
        } else {
            null
        },
        modifiedAt = modifiedAt,
        closeReason = closeReason,
    )

    @Test
    fun `the B page shows the full terms and the documents`() {
        val view = view(withAgent)

        assertEquals("to-send", view.state)
        assertEquals("Ariane Tchouta", view.customerName)
        assertEquals(MandateRules.Tag("À transmettre", "warning"), view.tag)
        assertEquals("Location", view.typeLabel)
        assertFalse(view.sale)
        assertEquals("Appartement · 2 chambres", view.listingTitle)
        assertEquals("Bonapriso, Douala", view.place)
        assertEquals("/listings/3012", view.listingUrl)
        assertTrue(view.terms.any { it.label == "Loyer mensuel" && it.value == FORMATTER.money(235_000) + " / mois" })
        assertTrue(view.documents.isNotEmpty())
        assertTrue(view.transmittable)
    }

    @Test
    fun `the parties list the seller, the buyer's agent, and omit B`() {
        val view = view(withAgent)

        assertEquals(
            listOf(
                OfferPartyView("Propriétaire", "Mme Ngo Bassong"),
                OfferPartyView("Locataire", "Ariane Tchouta"),
                OfferPartyView("Agent de l'acheteur", "Serge Ngono", "https://wa.me/237670000001"),
            ),
            view.parties,
        )
    }

    @Test
    fun `the sale parties read Propriétaire and Acheteur`() {
        val view = ReceivedOfferViews.of(
            withAgent.copy(
                listingType = com.wutsi.ndopify.listing.dto.ListingType.SALE,
                sellerName = "M. Etoundi",
            ),
            OfferFixtures.SALE,
            LOCATIONS,
            FORMATTER,
            true,
            sellerAgent = sellerAgent,
            buyerAgent = buyerAgent,
            agentId = 30,
        )

        assertEquals(listOf("Propriétaire", "Acheteur", "Agent de l'acheteur"), view.parties.map { it.role })
        assertEquals("M. Etoundi", view.parties.first().name)
    }

    @Test
    fun `the page carries the listing's facts and asks`() {
        val view = view(withAgent)

        val listing = view.listing!!
        assertEquals(listOf("2 chambres", "Meublé"), listing.facts.map { it.value })
        assertEquals(
            listOf("Loyer demandé", "Avance demandée", "Caution demandée", "Durée du bail demandée"),
            listing.asks.map { it.label },
        )
        assertEquals("/listings/3012", listing.url)
    }

    @Test
    fun `a failed listing read leaves the parties and no listing view`() {
        val view = ReceivedOfferViews.of(
            withAgent, null, LOCATIONS, FORMATTER, false,
            sellerAgent = sellerAgent, buyerAgent = buyerAgent, agentId = 30,
        )

        assertNull(view.listing)
        assertEquals(3, view.parties.size)
    }

    @Test
    fun `with the owner the page has no action`() {
        val view = view(withAgent.copy(status = OfferStatus.WITH_OWNER, transmittedAt = OfferFixtures.DECIDED))

        assertEquals("with-owner", view.state)
        assertEquals(MandateRules.Tag("Attente du propriétaire", "info"), view.tag)
        assertFalse(view.transmittable)
        assertEquals(FORMATTER.date(OfferFixtures.DECIDED) + " à " + FORMATTER.time(OfferFixtures.DECIDED), view.transmittedAt)
    }

    @Test
    fun `the expired state carries the owner deadline and no action`() {
        val view = view(
            withAgent.copy(
                status = OfferStatus.EXPIRED,
                transmittedAt = OfferFixtures.DECIDED,
                ownerDeadline = OfferFixtures.DEADLINE,
            ),
        )

        assertEquals("expired", view.state)
        assertEquals(MandateRules.Tag("Expirée", "warning"), view.tag)
        assertEquals(FORMATTER.date(OfferFixtures.DEADLINE), view.ownerDeadline)
        assertFalse(view.transmittable)
    }

    @Test
    fun `the owner's relayed refusal names the reason and Precisions`() {
        val view = view(ownerRefused)

        assertEquals("owner-refused", view.state)
        assertEquals(MandateRules.Tag("Refusée", "neutral"), view.tag)
        assertEquals("Conditions", view.ownerRefusal?.reasonLabel)
        assertEquals("Je veux un bail de 2 ans minimum.", view.ownerRefusal?.comment)
        assertTrue(view.ownerRefusal!!.relayed)
        assertEquals("Marlyse Tchana", view.ownerRefusal?.relayedBy)
        assertFalse(view.transmittable)
    }

    @Test
    fun `AC2 - an ended mandate's received offer reads read-only with past-neutral tags`() {
        val toSend = view(withAgent, readOnly = true)
        val withOwner = view(
            withAgent.copy(status = OfferStatus.WITH_OWNER, transmittedAt = OfferFixtures.DECIDED),
            readOnly = true,
        )
        assertTrue(toSend.readOnly)
        assertEquals(MandateRules.Tag("Non transmise", "neutral"), toSend.tag)
        assertFalse(toSend.transmittable)
        assertEquals(MandateRules.Tag("Transmise", "info"), withOwner.tag)
        assertFalse(withOwner.transmittable)
        // refused, expired and closed states keep their labels:
        assertEquals(MandateRules.Tag("Expirée", "warning"), view(withAgent.copy(status = OfferStatus.EXPIRED), readOnly = true).tag)
        assertEquals(MandateRules.Tag("Acceptée", "success"), view(ownerApproved, readOnly = true).tag)
        assertEquals(MandateRules.Tag("Refusée", "neutral"), view(ownerRefused, readOnly = true).tag)
        assertEquals(
            MandateRules.Tag("Clôturée", "success"),
            view(ownerApproved.copy(closedAt = OfferFixtures.CLOSED), readOnly = true).tag,
        )
        // the active page is unchanged:
        val active = view(withAgent)
        assertFalse(active.readOnly)
        assertTrue(active.transmittable)
        assertEquals(MandateRules.Tag("À transmettre", "warning"), active.tag)
        assertEquals(
            MandateRules.Tag("Attente du propriétaire", "info"),
            view(withAgent.copy(status = OfferStatus.WITH_OWNER, transmittedAt = OfferFixtures.DECIDED)).tag,
        )
    }

    @Test
    fun `an admin reads the page without actions`() {
        val view = view(withAgent, actor = false)

        assertFalse(view.transmittable)
    }

    @Test
    fun `AC2 - an offer awaiting the owner is resendable on an active mandate only`() {
        val withOwner = withAgent.copy(
            status = OfferStatus.WITH_OWNER,
            transmittedAt = OfferFixtures.DECIDED,
            ownerDeadline = OfferFixtures.DEADLINE,
        )

        assertTrue(view(withOwner).resendable)
        assertFalse(view(withOwner, readOnly = true).resendable)
        assertFalse(view(withOwner, actor = false).resendable)
        assertFalse(view(withAgent).resendable)
        assertFalse(
            view(withAgent.copy(status = OfferStatus.EXPIRED, ownerDeadline = OfferFixtures.DEADLINE)).resendable,
        )
        assertFalse(view(ownerApproved).resendable)
    }

    // #520: the accepted offer closed at its price.

    @Test
    fun `an accepted offer carries both approval dates`() {
        val view = view(ownerApproved)

        assertEquals("owner-approved", view.state)
        assertEquals(MandateRules.Tag("Acceptée", "success"), view.tag)
        assertEquals(FORMATTER.date(OfferFixtures.DECIDED), view.buyerApprovedAt)
        assertEquals(FORMATTER.date(OfferFixtures.DECIDED), view.ownerApprovedAt)
    }

    @Test
    fun `the closed badge is Cloturee in success`() {
        val view = view(ownerApproved.copy(closedAt = OfferFixtures.CLOSED))

        assertEquals("closed", view.state)
        assertEquals(MandateRules.Tag("Clôturée", "success"), view.tag)
        assertEquals(FORMATTER.date(OfferFixtures.DECIDED), view.buyerApprovedAt)
        assertEquals(FORMATTER.date(OfferFixtures.DECIDED), view.ownerApprovedAt)
        assertFalse(view.transmittable)
    }

    // #519: A declared the accepted deal sans suite.

    @Test
    fun `B reads the fall-through with the reason and Precisions and no action`() {
        val fallenThrough = ownerApproved.copy(
            closedAt = OfferFixtures.CLOSED,
            closeReason = OfferCloseReason.FALL_THROUGH,
            fallThroughReason = OfferFallThroughReason.BUYER_WITHDRAWS,
            fallThroughComment = "Le client a trouvé ailleurs.",
        )

        val view = view(fallenThrough)

        assertEquals("sans-suite", view.state)
        assertEquals(MandateRules.Tag("Annulée", "error"), view.tag)
        assertEquals("Le client renonce", view.fallThroughReasonLabel)
        assertEquals("Le client a trouvé ailleurs.", view.fallThroughComment)
        assertEquals(OfferViews.dateTime(OfferFixtures.CLOSED, FORMATTER), view.closedAt)
        assertFalse(view.transmittable)
    }

    @Test
    fun `the thread row dates the fall-through with its reason`() {
        val row = ReceivedOfferViews.section(
            listOf(
                summary(OfferStatus.OWNER_APPROVED).copy(
                    closedAt = OfferFixtures.CLOSED,
                    closeReason = OfferCloseReason.FALL_THROUGH,
                    fallThroughReason = OfferFallThroughReason.FINANCING_DECLINED,
                ),
            ),
            mandate,
            FORMATTER,
        ).rows.single()

        assertEquals(MandateRules.Tag("Annulée", "error"), row.tag)
        assertEquals(
            "sans suite le ${FORMATTER.date(OfferFixtures.CLOSED)} · Financement de l'acheteur refusé",
            row.dateLine,
        )
        assertNull(row.answer)
    }

    @Test
    fun `the thread lists the received offers newest first with B's tone`() {
        val section = ReceivedOfferViews.section(
            listOf(
                summary(OfferStatus.OWNER_APPROVED, modifiedAt = OfferFixtures.CREATED),
                summary(
                    OfferStatus.CLOSED_BY_ACCEPTANCE,
                    id = 8009,
                    modifiedAt = OfferFixtures.DECIDED,
                    closeReason = OfferCloseReason.OTHER_OFFER_ACCEPTED,
                ),
            ),
            mandate,
            FORMATTER,
        )

        assertFalse(section.unavailable)
        assertEquals(listOf(8009L, 8010L), section.rows.map { it.id })
        val closed = section.rows.first()
        assertEquals("/mandates/203/offers-received/8009?back=/mandates/203%23offers-title", closed.href)
        assertEquals(MandateRules.Tag("Refusée", "neutral"), closed.tag)
        assertEquals("Ariane Tchouta", closed.customerName)
        assertEquals(MandateLabels.price(RENTAL_SUMMARY.price, FORMATTER), closed.price)
        assertTrue(closed.dateLine.contains("fermée par l'acceptation"))

        val approved = section.rows.last()
        assertEquals(MandateRules.Tag("Acceptée", "success"), approved.tag)
        assertEquals(
            "Le propriétaire a accepté : les deux mandats sont sous offre, l'annonce reste visible et visitable.",
            approved.answer,
        )
    }

    @Test
    fun `the closure wording is shared with the offer labels`() {
        val section = ReceivedOfferViews.section(
            listOf(
                summary(
                    OfferStatus.CLOSED_BY_ACCEPTANCE,
                    id = 8009,
                    closeReason = OfferCloseReason.OTHER_OFFER_ACCEPTED,
                ),
                summary(
                    OfferStatus.CLOSED_BY_ACCEPTANCE,
                    id = 8011,
                    closeReason = OfferCloseReason.BUYER_ACCEPTED_OTHER_OFFER,
                ),
            ),
            mandate,
            FORMATTER,
        )
        val rows = section.rows.associateBy { it.id }

        assertEquals("fermée par l'acceptation d'une autre offre", OfferLabels.closeReasonText(OfferCloseReason.OTHER_OFFER_ACCEPTED))
        assertEquals("votre client a accepté une autre offre", OfferLabels.closeReasonText(OfferCloseReason.BUYER_ACCEPTED_OTHER_OFFER))
        assertEquals(
            "fermée par l'acceptation d'une autre offre · fermée le " + FORMATTER.date(OfferFixtures.DECIDED),
            rows.getValue(8009).dateLine,
        )
        assertEquals(
            "votre client a accepté une autre offre · fermée le " + FORMATTER.date(OfferFixtures.DECIDED),
            rows.getValue(8011).dateLine,
        )
    }

    @Test
    fun `the card carries the offer's number, price, date and B's badge`() {
        val card = ReceivedOfferViews.byMatch(listOf(summary(OfferStatus.WITH_AGENT)), 203, FORMATTER).values.single()

        assertEquals(8010L, card.offerId)
        assertEquals("OFF-2026-000042", card.number)
        assertEquals("/mandates/203/offers-received/8010?back=/mandates/203%23proposals-title", card.href)
        assertEquals(MandateLabels.price(RENTAL_SUMMARY.price, FORMATTER), card.price)
        assertEquals("envoyée à l'agent du bien le ${FORMATTER.date(OfferFixtures.DECIDED)}", card.date)
        assertEquals(MandateRules.Tag("À transmettre", "warning"), card.tag)
        assertTrue(card.transmittable)
        assertEquals("Ariane Tchouta", card.buyerName)
    }

    @Test
    fun `an admin sees the card without the transmission`() {
        val card = ReceivedOfferViews.byMatch(listOf(summary(OfferStatus.WITH_AGENT)), 203, FORMATTER, mayAct = false)
            .values.single()

        assertFalse(card.transmittable)
    }

    @Test
    fun `AC3 - a received-offer card returns to its listing mandate`() {
        val card = ReceivedOfferViews.byMatch(listOf(summary(OfferStatus.WITH_AGENT)), 203, FORMATTER).values.single()

        assertEquals("/mandates/203/offers-received/8010?back=/mandates/203%23proposals-title", card.href)
    }

    @Test
    fun `AC3 - a closed listing's received-offer row returns to its offers list`() {
        val closed = ReceivedOfferViews.section(
            listOf(
                summary(
                    OfferStatus.CLOSED_BY_ACCEPTANCE,
                    id = 8009,
                    closeReason = OfferCloseReason.OTHER_OFFER_ACCEPTED,
                ),
            ),
            mandate,
            FORMATTER,
        ).rows.single()

        assertEquals("/mandates/203/offers-received/8009?back=/mandates/203%23offers-title", closed.href)
    }

    @Test
    fun `a match keeps its newest offer`() {
        val older = summary(OfferStatus.OWNER_REFUSED).copy(id = 8001, createdAt = OfferFixtures.DECIDED, modifiedAt = OfferFixtures.DECIDED)
        val newer = summary(OfferStatus.WITH_OWNER).copy(id = 8020)

        val cards = ReceivedOfferViews.byMatch(listOf(newer, older), 203, FORMATTER)

        assertEquals(1, cards.size)
        assertEquals(8020L, cards.values.single().offerId)
    }

    @Test
    fun `a fallen-through offer keeps its Annulee badge and declaration date on the card`() {
        val fallenThrough = summary(OfferStatus.OWNER_APPROVED).copy(
            closedAt = OfferFixtures.CLOSED,
            closeReason = OfferCloseReason.FALL_THROUGH,
        )

        val card = ReceivedOfferViews.byMatch(listOf(fallenThrough), 203, FORMATTER).values.single()

        assertEquals(MandateRules.Tag("Annulée", "error"), card.tag)
        assertEquals("Sans suite le ${FORMATTER.date(OfferFixtures.CLOSED)}", card.date)
        assertTrue(card.ended)
        assertFalse(card.transmittable)
    }

    @Test
    fun `the closed list has no next action`() {
        val section = ReceivedOfferViews.section(listOf(summary(OfferStatus.WITH_AGENT)), mandate, FORMATTER)

        assertEquals(1, section.rows.size)
        assertFalse(section.unavailable)
        assertTrue(section.rows.single().dateLine.contains("accord de l'acheteur"))
    }

    @Test
    fun `a buyer-signed offer has no received state`() {
        val view = view(OfferFixtures.SIGNED_OFFER)

        assertEquals("other", view.state)
        assertFalse(view.transmittable)
    }

    @Test
    fun `an owner-refused row keeps its date and carries no reason segment`() {
        val row = ReceivedOfferViews.section(listOf(summary(OfferStatus.OWNER_REFUSED)), mandate, FORMATTER)
            .rows.single()

        assertEquals("refus le ${FORMATTER.date(OfferFixtures.DECIDED)}", row.dateLine)
        assertFalse(row.dateLine.contains("Autre"))
    }

    @Test
    fun `the with-owner row reads the deadline, the expired one the missed deadline`() {
        val withOwner = ReceivedOfferViews.section(
            listOf(summary(OfferStatus.WITH_OWNER).copy(ownerDeadline = OfferFixtures.DEADLINE)),
            mandate,
            FORMATTER,
        ).rows.single()
        assertEquals("réponse attendue avant le ${FORMATTER.date(OfferFixtures.DEADLINE)}", withOwner.dateLine)

        val expired = ReceivedOfferViews.section(
            listOf(summary(OfferStatus.EXPIRED).copy(ownerDeadline = OfferFixtures.DEADLINE)),
            mandate,
            FORMATTER,
        ).rows.single()
        assertEquals("délai dépassé le ${FORMATTER.date(OfferFixtures.DEADLINE)}", expired.dateLine)
    }

    @Test
    fun `offers null is unavailable, empty is not`() {
        assertTrue(ReceivedOfferViews.section(null, mandate, FORMATTER).unavailable)
        assertTrue(ReceivedOfferViews.section(null, mandate, FORMATTER).rows.isEmpty())

        val empty = ReceivedOfferViews.section(emptyList(), mandate, FORMATTER)
        assertFalse(empty.unavailable)
        assertTrue(empty.rows.isEmpty())
    }
}

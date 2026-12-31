package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.npc.service.TenantFixtures.FORMATTER
import com.wutsi.ndopify.npc.ui.agent.AgentCardView
import com.wutsi.ndopify.npc.ui.common.ReviewRowView
import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.AWAITING_OFFER
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.CLOSED
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.CLOSED_OFFER
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.CREATED
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.DEADLINE
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.DECIDED
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.EXPIRED_OFFER
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.FALLEN_THROUGH_OFFER
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.HASH
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.LOCATIONS
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.NOW
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.OWNER_APPROVED_OFFER
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.REFUSED_OFFER
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.RENTAL
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.RENTAL_OFFER
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.SALE
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.SALE_OFFER
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.SENT
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.SIGNED_OFFER
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.WITHDRAWN
import com.wutsi.ndopify.npc.ui.offer.OfferFixtures.WITHDRAWN_OFFER
import com.wutsi.ndopify.offer.dto.OfferCloseReason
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

class OfferViewsTest {
    @Test
    fun `a rental draft reads its property, its terms and its document`() {
        val view = OfferViews.of(RENTAL_OFFER, RENTAL, LOCATIONS, "Sandrine Eboa", FORMATTER)

        assertEquals(8002L, view.id)
        assertEquals("OFF-2026-000042", view.number)
        assertEquals(MandateRules.Tag("Brouillon", "neutral"), view.tag)
        assertEquals("Location", view.typeLabel)
        assertFalse(view.sale)
        assertEquals("Appartement · 2 chambres", view.listingTitle)
        assertEquals("Bonapriso, Douala", view.place)
        assertEquals("/listings/3012", view.listingUrl)
        assertEquals("Sandrine Eboa", view.customerName)
        assertEquals(FORMATTER.date(CREATED), view.createdAt)
        assertEquals(204L, view.mandateId)
        assertTrue(view.editable)
        assertTrue(view.deletable)
        assertEquals(
            listOf(
                ReviewRowView("Loyer mensuel", FORMATTER.money(235_000) + " / mois"),
                ReviewRowView("Avance", "3 mois"),
                ReviewRowView("Caution", "2 mois"),
                ReviewRowView("Durée du bail", "12 mois"),
                ReviewRowView("Commentaire", RENTAL_OFFER.comment.orEmpty(), multiline = true),
            ),
            view.terms,
        )
        assertEquals(1, view.documents.size)
        assertEquals("Bulletin de paie", view.documents.single().typeLabel)
    }

    @Test
    fun `a sale draft reads the price and the arrhes`() {
        val view = OfferViews.of(SALE_OFFER, SALE, LOCATIONS, "Patrice Owona", FORMATTER)

        assertEquals("Vente", view.typeLabel)
        assertTrue(view.sale)
        assertEquals("Villa · 4 chambres", view.listingTitle)
        assertEquals(
            listOf(
                ReviewRowView("Prix", FORMATTER.money(240_000_000)),
                ReviewRowView("Arrhes", FORMATTER.money(5_000_000)),
                ReviewRowView("Commentaire", SALE_OFFER.comment.orEmpty(), multiline = true),
            ),
            view.terms,
        )
    }

    @Test
    fun `a missing listing leaves the property line with the listing number`() {
        val view = OfferViews.of(RENTAL_OFFER, null, LOCATIONS, null, FORMATTER)

        assertEquals("Annonce n° 3012", view.listingTitle)
        assertNull(view.place)
        assertNull(view.customerName)
    }

    @Test
    fun `a sale without arrhes has no row`() {
        val view = OfferViews.of(SALE_OFFER.copy(earnestMoney = null), SALE, LOCATIONS, null, FORMATTER)

        assertFalse(view.terms.any { it.label == "Arrhes" })
    }

    @Test
    fun `the form's property is the listing's label, place and asked price`() {
        val property = OfferViews.property(RENTAL, LOCATIONS, FORMATTER)

        assertEquals("Appartement · 2 chambres", property.title)
        assertEquals("Bonapriso, Douala", property.place)
        assertEquals("Appartement · 2 chambres · Bonapriso, Douala", property.label)
        assertEquals(3012L, property.listingId)
        assertEquals(FORMATTER.money(300_000) + " / mois", property.askedPrice)
        assertTrue(property.linked)
    }

    @Test
    fun `a property that can't be read keeps its listing number`() {
        val property = OfferViews.property(null, 3012, LOCATIONS, FORMATTER)

        assertEquals("Annonce n° 3012", property.label)
        assertNull(property.place)
        assertNull(property.askedPrice)
        assertFalse(property.linked)
    }

    // #591: the form's per-term asks and signed delta.

    @Test
    fun `the form's property carries the listing's asks`() {
        val property = OfferViews.property(RENTAL, LOCATIONS, FORMATTER)

        assertEquals(300_000L, property.askedPriceValue)
        assertEquals(" / mois", property.askedPricePeriod)
        assertEquals("3 mois", property.askedAdvance)
        assertEquals("2 mois", property.askedDeposit)
        assertEquals("12 mois", property.askedLeaseTerm)
    }

    @Test
    fun `a missing listing leaves the asks unknown`() {
        val property = OfferViews.property(null, 3012, emptyMap(), FORMATTER)

        assertNull(property.askedPriceValue)
        assertNull(property.askedPricePeriod)
        assertNull(property.askedAdvance)
        assertNull(property.askedDeposit)
        assertNull(property.askedLeaseTerm)
    }

    @Test
    fun `a listing that states no advance, deposit or lease term asks none of them`() {
        val listing = RENTAL.copy(advanceRent = null, securityDeposit = null, leaseTerm = null)
        val property = OfferViews.property(listing, LOCATIONS, FORMATTER)
        val view = OfferViews.of(RENTAL_OFFER, listing, LOCATIONS, null, FORMATTER)

        assertNull(property.askedAdvance)
        assertNull(property.askedDeposit)
        assertNull(property.askedLeaseTerm)
        assertEquals(listOf("Loyer demandé"), view.listing!!.asks.map { it.label })
    }

    @Test
    fun `a zero advance or caution is asked as none`() {
        val property = OfferViews.property(RENTAL.copy(advanceRent = 0, securityDeposit = 0), LOCATIONS, FORMATTER)

        assertEquals("Pas d'avance", property.askedAdvance)
        assertEquals("Pas de caution", property.askedDeposit)
    }

    @Test
    fun `the delta is signed, compact and tenant-formatted`() {
        assertEquals(
            OfferPriceDeltaView("-65K FCFA / mois", "below"),
            OfferViews.priceDelta(OfferForm(rent = "235 000"), RENTAL, FORMATTER),
        )
        assertEquals(
            OfferPriceDeltaView("+20K FCFA / mois", "above"),
            OfferViews.priceDelta(OfferForm(rent = "320 000"), RENTAL, FORMATTER),
        )
        assertNull(OfferViews.priceDelta(OfferForm(rent = "300 000"), RENTAL, FORMATTER))
        assertNull(OfferViews.priceDelta(OfferForm(rent = ""), RENTAL, FORMATTER))
        assertEquals(
            OfferPriceDeltaView("-10M FCFA", "below"),
            OfferViews.priceDelta(OfferForm(price = "240 000 000"), SALE, FORMATTER),
        )
    }

    // #515: the sent states

    private fun dateTime(date: Date): String = "${FORMATTER.date(date)} à ${FORMATTER.time(date)}"

    private fun of(offer: com.wutsi.ndopify.offer.dto.Offer, actor: Boolean = true, now: Date = NOW) =
        OfferViews.of(offer, RENTAL, LOCATIONS, offer.customerName, FORMATTER, actor, now)

    @Test
    fun `a draft is sendable, not withdrawable, and has no new-offer link`() {
        val view = of(RENTAL_OFFER)

        assertEquals("draft", view.state)
        assertTrue(view.sendable)
        assertFalse(view.withdrawable)
        assertNull(view.reofferUrl)
        assertNull(view.sentAt)
        assertNull(view.deadline)
    }

    @Test
    fun `an awaiting offer shows its send date and time and its deadline as a date only`() {
        val view = of(AWAITING_OFFER)

        assertEquals("awaiting", view.state)
        assertEquals(MandateRules.Tag("Attente client", "neutral"), view.tag)
        assertEquals(dateTime(SENT), view.sentAt)
        assertEquals(FORMATTER.date(DEADLINE), view.deadline)
        assertFalse(view.editable)
        assertFalse(view.deletable)
        assertFalse(view.sendable)
        assertTrue(view.withdrawable)
        assertNull(view.reofferUrl)
        assertNull(view.refusal)
    }

    @Test
    fun `an awaiting offer past its deadline is not withdrawable`() {
        val view = of(AWAITING_OFFER, now = Date(DEADLINE.time + 1))

        assertFalse(view.withdrawable)
    }

    @Test
    fun `AC1 - an awaiting offer is resendable to its agent before the deadline only`() {
        assertTrue(of(AWAITING_OFFER).resendable)
        assertFalse(of(RENTAL_OFFER).resendable)
        assertFalse(of(SIGNED_OFFER).resendable)
        assertFalse(of(AWAITING_OFFER.copy(status = OfferStatus.WITH_OWNER)).resendable)
        assertFalse(of(EXPIRED_OFFER).resendable)
        assertFalse(of(AWAITING_OFFER, now = Date(DEADLINE.time + 1)).resendable)
        assertFalse(of(AWAITING_OFFER, actor = false).resendable)
    }

    @Test
    fun `a signed offer keeps the buyer's approval date and no signature block`() {
        val view = of(SIGNED_OFFER)

        assertEquals(FORMATTER.date(DECIDED), view.buyerApprovedAt)
        assertNull(view.refusal)
    }

    @Test
    fun `a refused offer shows the refusal and its Precisions, and offers a new offer`() {
        val view = of(REFUSED_OFFER)

        assertEquals("refused", view.state)
        assertEquals(MandateRules.Tag("Refusée par votre client", "warning"), view.tag)
        assertEquals(dateTime(DECIDED), view.refusal?.decidedAt)
        assertEquals("Le loyer dépasse mon budget, je peux aller jusqu'à 220 000 FCFA.", view.refusal?.comment)
        assertFalse(view.withdrawable)
        assertEquals("/mandates/204/offers/new?match=9008", view.reofferUrl)
    }

    @Test
    fun `a refusal without a comment has no Precisions`() {
        val refused = REFUSED_OFFER.copy(signatures = REFUSED_OFFER.signatures.map { it.copy(comment = "  ") })

        assertNull(of(refused).refusal?.comment)
    }

    @Test
    fun `a withdrawn offer shows its date and time and offers a new offer`() {
        val view = of(WITHDRAWN_OFFER)

        assertEquals("withdrawn", view.state)
        assertEquals(MandateRules.Tag("Retirée", "neutral"), view.tag)
        assertEquals(dateTime(WITHDRAWN), view.withdrawnAt)
        assertFalse(view.withdrawable)
        assertEquals("/mandates/204/offers/new?match=9008", view.reofferUrl)
    }

    @Test
    fun `an expired offer keeps its deadline date and offers a new offer`() {
        val view = of(EXPIRED_OFFER)

        assertEquals("expired", view.state)
        assertEquals(MandateRules.Tag("Expirée", "warning"), view.tag)
        assertEquals(FORMATTER.date(DEADLINE), view.deadline)
        assertFalse(view.withdrawable)
        assertEquals("/mandates/204/offers/new?match=9008", view.reofferUrl)
    }

    @Test
    fun `an admin reads every state without any action`() {
        listOf(RENTAL_OFFER, AWAITING_OFFER, SIGNED_OFFER, REFUSED_OFFER, WITHDRAWN_OFFER, EXPIRED_OFFER).forEach {
            val view = of(it, actor = false)
            assertFalse(view.editable, it.status.name)
            assertFalse(view.deletable, it.status.name)
            assertFalse(view.sendable, it.status.name)
            assertFalse(view.withdrawable, it.status.name)
            assertNull(view.reofferUrl, it.status.name)
        }
    }

    // #516: the handoff, the owner's answer and a competing offer closed by an acceptance.

    private val forwarded = DECIDED
    private val ownerApproved = OfferSignature(
        role = OfferSignatureRole.OWNER,
        decision = OfferSignatureDecision.SIGNED,
        legalName = "Rodrigue Essomba",
        decidedAt = DECIDED,
        signatureHash = HASH,
    )
    private val ownerRefused = OfferSignature(
        role = OfferSignatureRole.OWNER,
        decision = OfferSignatureDecision.REFUSED,
        legalName = "Rodrigue Essomba",
        decidedAt = DECIDED,
        reason = OfferRefusalReason.TERMS,
        comment = "Le propriétaire veut un bail de 2 ans minimum.",
    )

    private val withAgentOffer = SIGNED_OFFER.copy(
        status = OfferStatus.WITH_AGENT,
        forwardedAt = forwarded,
        modifiedAt = forwarded,
    )
    private val withOwnerOffer = withAgentOffer.copy(
        status = OfferStatus.WITH_OWNER,
        transmittedAt = forwarded,
        modifiedAt = forwarded,
    )
    private val ownerExpiredOffer = withOwnerOffer.copy(
        status = OfferStatus.EXPIRED,
        ownerDeadline = DEADLINE,
        expiredAt = DEADLINE,
    )
    private val ownerApprovedOffer = withOwnerOffer.copy(
        status = OfferStatus.OWNER_APPROVED,
        signatures = listOf(OfferFixtures.SIGNATURE, ownerApproved),
    )
    private val ownerRefusedOffer = withOwnerOffer.copy(
        status = OfferStatus.OWNER_REFUSED,
        signatures = listOf(OfferFixtures.SIGNATURE, ownerRefused),
        closedAt = DECIDED,
    )
    private val closedOffer = withOwnerOffer.copy(
        status = OfferStatus.CLOSED_BY_ACCEPTANCE,
        closeReason = OfferCloseReason.BUYER_ACCEPTED_OTHER_OFFER,
        closedAt = DECIDED,
    )

    private fun handoff(
        offer: com.wutsi.ndopify.offer.dto.Offer,
        listingAgent: Boolean = false,
        searchActive: Boolean = true,
        underOffer: Boolean = false,
        actor: Boolean = true,
        forwardBlocked: String? = null,
        listingSideActive: Boolean = false,
    ) = OfferViews.of(
        offer,
        RENTAL,
        LOCATIONS,
        offer.customerName,
        FORMATTER,
        actor = actor,
        now = NOW,
        listingAgent = listingAgent,
        searchActive = searchActive,
        searchUnderOffer = underOffer,
        forwardBlocked = forwardBlocked,
        listingSideActive = listingSideActive,
    )

    @Test
    fun `a buyer-signed offer on A's side is forwardable`() {
        val view = handoff(SIGNED_OFFER, forwardBlocked = "search-mandate")

        assertEquals("signed", view.state)
        assertTrue(view.forwardable)
        assertEquals("search-mandate", view.forwardBlocked)
        assertNull(view.listingSide)
        assertTrue(view.withdrawable)
    }

    @Test
    fun `a buyer-signed offer on the own inventory is still forwardable`() {
        val view = handoff(SIGNED_OFFER, listingAgent = true)

        assertTrue(view.forwardable)
        assertNull(view.listingSide)
        assertTrue(view.selfListing)
    }

    @Test
    fun `AC5 - a same-Agent offer carries the listing side's transmit action on the page`() {
        val view = handoff(withAgentOffer, listingAgent = true, listingSideActive = true)

        val side = view.listingSide!!
        assertEquals("Côté annonce", side.heading)
        assertEquals("transmit", side.action)
        assertEquals("Transmettre au propriétaire", side.actionLabel)
        assertTrue(side.body.contains("Sandrine Eboa"))
        assertTrue(side.body.contains("transmettez-la à votre propriétaire"))
        assertNull(view.forwardBlocked)
        assertFalse(view.forwardable)
    }

    @Test
    fun `AC5 - a same-Agent sale says vendeur and an awaiting offer offers the resend`() {
        val sale = OfferViews.of(
            SALE_OFFER.copy(status = OfferStatus.WITH_AGENT, signatures = listOf(OfferFixtures.SIGNATURE)),
            SALE,
            LOCATIONS,
            "Patrice Owona",
            FORMATTER,
            actor = true,
            now = NOW,
            listingAgent = true,
            listingSideActive = true,
        )

        assertEquals("transmit", sale.listingSide?.action)
        assertEquals("Transmettre au vendeur", sale.listingSide?.actionLabel)

        val awaiting = handoff(withOwnerOffer, listingAgent = true, listingSideActive = true)
        assertEquals("resend", awaiting.listingSide?.action)
        assertEquals("Renvoyer l'e-mail", awaiting.listingSide?.actionLabel)
        assertEquals("La réponse de votre propriétaire est attendue.", awaiting.listingSide?.body)
    }

    @Test
    fun `AC5 - the listing side's block is absent unless the reader holds both sides and the listing mandate allows it`() {
        val both = handoff(ownerApprovedOffer, listingAgent = true, listingSideActive = true)
        assertEquals("/listings/3012", both.listingSide?.linkUrl)
        assertEquals("Voir l'annonce sous offre", both.listingSide?.linkLabel)
        assertNull(both.listingSide?.action)
        val inactive = handoff(withAgentOffer, listingAgent = true, listingSideActive = false)
        assertNull(inactive.listingSide)
        val buyerOnly = handoff(withAgentOffer, listingAgent = false, listingSideActive = true)
        assertNull(buyerOnly.listingSide)
    }

    @Test
    fun `with the listing's agent`() {
        val view = handoff(withAgentOffer)

        assertEquals("with-agent", view.state)
        assertEquals(MandateRules.Tag("Chez l'agent du bien", "info"), view.tag)
        assertEquals(dateTime(forwarded), view.forwardedAt)
        assertFalse(view.forwardable)
        assertTrue(view.withdrawable)
        assertNull(view.reofferUrl)
    }

    @Test
    fun `a with-agent offer is withdrawable`() {
        assertTrue(handoff(withAgentOffer).withdrawable)
    }

    @Test
    fun `a with-owner offer is not withdrawable`() {
        assertFalse(handoff(withOwnerOffer).withdrawable)
    }

    @Test
    fun `with the owner`() {
        val view = handoff(withOwnerOffer, listingAgent = true)

        assertEquals("with-owner", view.state)
        assertEquals(MandateRules.Tag("Chez le propriétaire", "info"), view.tag)
        assertEquals(dateTime(forwarded), view.transmittedAt)
        assertNull(view.ownerSignature)
        assertNull(view.ownerRefusal)
    }

    @Test
    fun `with the owner carries the owner deadline`() {
        val view = handoff(withOwnerOffer.copy(ownerDeadline = DEADLINE))

        assertEquals(FORMATTER.date(DEADLINE), view.ownerDeadline)
        assertFalse(view.expiredByOwner)
    }

    @Test
    fun `expired by the owner carries the owner deadline and the reoffer`() {
        val view = handoff(ownerExpiredOffer)

        assertEquals("expired", view.state)
        assertTrue(view.expiredByOwner)
        assertEquals(FORMATTER.date(DEADLINE), view.ownerDeadline)
        assertEquals("/mandates/204/offers/new?match=9008", view.reofferUrl)
    }

    @Test
    fun `the owner approved`() {
        val view = handoff(ownerApprovedOffer)

        assertEquals("owner-approved", view.state)
        assertEquals(MandateRules.Tag("Acceptée", "success"), view.tag)
        assertEquals("Rodrigue Essomba", view.ownerSignature?.legalName)
        assertEquals(dateTime(DECIDED), view.ownerSignature?.decidedAt)
        assertNull(view.ownerRefusal)
        assertFalse(view.withdrawable)
        assertNull(view.reofferUrl)
    }

    @Test
    fun `the owner refused is warning on A and offers a new offer`() {
        val view = handoff(ownerRefusedOffer)

        assertEquals("owner-refused", view.state)
        assertEquals(MandateRules.Tag("Refusée", "warning"), view.tag)
        assertEquals("Conditions", view.ownerRefusal?.reasonLabel)
        assertEquals("Le propriétaire veut un bail de 2 ans minimum.", view.ownerRefusal?.comment)
        assertFalse(view.ownerRefusal!!.relayed)
        assertEquals("/mandates/204/offers/new?match=9008", view.reofferUrl)
    }

    @Test
    fun `a relayed refusal reads its relayed mark and no new offer on a moved-on search`() {
        val relayed = ownerRefusedOffer.copy(
            signatures = listOf(
                OfferFixtures.SIGNATURE,
                ownerRefused.copy(relayed = true, relayedBy = "Marlyse Tchana"),
            ),
        )
        val view = handoff(relayed, searchActive = false)

        assertTrue(view.ownerRefusal!!.relayed)
        assertEquals("Marlyse Tchana", view.ownerRefusal?.relayedBy)
        assertNull(view.reofferUrl)
    }

    @Test
    fun `the owner's refusal is neutral on the listing side`() {
        val view = handoff(ownerRefusedOffer, listingAgent = true)

        assertEquals(MandateRules.Tag("Refusée", "neutral"), view.tag)
    }

    @Test
    fun `closed by the buyer's other acceptance`() {
        val view = handoff(closedOffer)

        assertEquals("closed-by-acceptance", view.state)
        assertEquals(MandateRules.Tag("Refusée", "neutral"), view.tag)
        assertEquals("Votre client a accepté une autre offre", view.closeReasonLabel)
        assertEquals(dateTime(DECIDED), view.closedAt)
        assertNull(view.reofferUrl)
    }

    @Test
    fun `closed by another buyer's acceptance`() {
        val view = handoff(
            closedOffer.copy(closeReason = OfferCloseReason.OTHER_OFFER_ACCEPTED),
            listingAgent = true,
        )

        assertEquals("Votre propriétaire a accepté une autre offre", view.closeReasonLabel)
        assertEquals(MandateRules.Tag("Refusée", "neutral"), view.tag)
        assertNull(view.reofferUrl)
    }

    @Test
    fun `the owner signature keeps its name and date, no proof`() {
        val view = handoff(ownerApprovedOffer)

        assertEquals("Rodrigue Essomba", view.ownerSignature?.legalName)
        assertEquals(dateTime(DECIDED), view.ownerSignature?.decidedAt)
    }

    // #520: the accepted offer closed at its price.

    @Test
    fun `an accepted offer carries both approval dates and is closeable only under offer`() {
        val underOffer = handoff(ownerApprovedOffer, underOffer = true)

        assertEquals(FORMATTER.date(DECIDED), underOffer.buyerApprovedAt)
        assertEquals(FORMATTER.date(DECIDED), underOffer.ownerApprovedAt)
        assertTrue(underOffer.closeable)

        assertFalse(handoff(ownerApprovedOffer).closeable)
        assertFalse(handoff(ownerApprovedOffer, underOffer = true, actor = false).closeable)
    }

    @Test
    fun `a closed accepted offer reads closed with its date and no action`() {
        val view = handoff(CLOSED_OFFER, underOffer = true)

        assertEquals("closed", view.state)
        assertEquals(MandateRules.Tag("Clôturée", "success"), view.tag)
        assertEquals(dateTime(CLOSED), view.closedAt)
        assertEquals(FORMATTER.date(CLOSED), view.closedOn)
        assertEquals(FORMATTER.date(DECIDED), view.buyerApprovedAt)
        assertEquals(FORMATTER.date(DECIDED), view.ownerApprovedAt)
        assertFalse(view.closeable)
        assertNull(view.reofferUrl)
    }

    // #519: the accepted deal fell through.

    @Test
    fun `sans-suite when the deal fell through`() {
        val view = handoff(FALLEN_THROUGH_OFFER)

        assertEquals("sans-suite", view.state)
        assertEquals(MandateRules.Tag("Annulée", "error"), view.tag)
        assertEquals(dateTime(CLOSED), view.closedAt)
        assertNull(view.closedOn)
        assertEquals("Le bien n'est plus disponible", view.fallThroughReasonLabel)
        assertEquals("Le bien a été vendu", view.fallThroughComment)
        assertFalse(view.closeable)
        assertFalse(view.fallThroughable)
    }

    @Test
    fun `fallThroughable only for the search agent on an accepted open offer`() {
        assertTrue(handoff(OWNER_APPROVED_OFFER, underOffer = true).fallThroughable)
        // Own inventory: the search's agent is the listing's agent too, and ndopify-server accepts her declaration.
        assertTrue(handoff(OWNER_APPROVED_OFFER, underOffer = true, listingAgent = true).fallThroughable)

        assertFalse(handoff(OWNER_APPROVED_OFFER).fallThroughable) // the search mandate is not under offer
        assertFalse(handoff(OWNER_APPROVED_OFFER, underOffer = true, actor = false).fallThroughable)
        assertFalse(handoff(OWNER_APPROVED_OFFER, underOffer = true, actor = false, listingAgent = true).fallThroughable)
        assertFalse(handoff(CLOSED_OFFER, underOffer = true).fallThroughable)
        assertFalse(handoff(FALLEN_THROUGH_OFFER, underOffer = true).fallThroughable)
    }

    @Test
    fun `a fall-through reoffers from the same match`() {
        val view = handoff(FALLEN_THROUGH_OFFER)

        assertEquals("/mandates/204/offers/new?match=9008", view.reofferUrl)
    }

    @Test
    fun `a closed accepted offer does not reoffer`() {
        assertNull(handoff(CLOSED_OFFER, searchActive = true).reofferUrl)
    }

    // #629: Les parties — the seller, both agents and the buyer, the signed-in agent omitted.

    private val sellerAgent = AgentCardView(
        id = 30,
        name = "Marlyse Tchana",
        initials = "MT",
        photoUrl = null,
        whatsappUrl = "https://wa.me/237677123456",
        profileUrl = "/agent?id=30",
    )
    private val buyerAgent = AgentCardView(
        id = 20,
        name = "Serge Ngono",
        initials = "SN",
        photoUrl = null,
        whatsappUrl = "https://wa.me/237670000001",
        profileUrl = "/agent?id=20",
    )

    private fun partiesView(
        offer: com.wutsi.ndopify.offer.dto.Offer,
        listing: com.wutsi.ndopify.listing.dto.Listing?,
        seller: AgentCardView? = sellerAgent,
        buyer: AgentCardView? = buyerAgent,
        agentId: Long = 20,
    ) = OfferViews.of(
        offer,
        listing,
        LOCATIONS,
        offer.customerName.ifBlank { null },
        FORMATTER,
        sellerAgent = seller,
        buyerAgent = buyer,
        agentId = agentId,
    )

    @Test
    fun `the parties list the seller, the seller's agent and the buyer, and omit A`() {
        val view = partiesView(RENTAL_OFFER.copy(customerName = "Sandrine Eboa"), RENTAL)

        assertEquals(
            listOf(
                OfferPartyView("Propriétaire", "Mme Ngo Bassong"),
                OfferPartyView("Agent du propriétaire", "Marlyse Tchana", "https://wa.me/237677123456"),
                OfferPartyView("Locataire", "Sandrine Eboa"),
            ),
            view.parties,
        )
    }

    @Test
    fun `the sale parties read Propriétaire, Acheteur and their agents`() {
        val view = partiesView(
            SALE_OFFER.copy(customerName = "Patrice Owona", sellerName = "M. Etoundi"),
            SALE,
        )

        assertEquals(
            listOf("Propriétaire", "Agent du propriétaire", "Acheteur"),
            view.parties.map { it.role },
        )
        assertEquals(listOf("M. Etoundi", "Marlyse Tchana", "Patrice Owona"), view.parties.map { it.name })
    }

    @Test
    fun `an own-inventory offer shows only the two customers`() {
        val view = partiesView(
            RENTAL_OFFER.copy(customerName = "Sandrine Eboa", sellerAgentId = 20),
            RENTAL,
            seller = buyerAgent,
        )

        assertEquals(listOf("Propriétaire", "Locataire"), view.parties.map { it.role })
    }

    @Test
    fun `an admin sees both agents`() {
        val view = partiesView(RENTAL_OFFER.copy(customerName = "Sandrine Eboa"), RENTAL, agentId = -1)

        assertEquals(
            listOf("Propriétaire", "Agent du propriétaire", "Locataire", "Agent de l'acheteur"),
            view.parties.map { it.role },
        )
        assertEquals("Serge Ngono", view.parties.last().name)
        assertEquals("https://wa.me/237670000001", view.parties.last().whatsappUrl)
    }

    @Test
    fun `an unreadable agent reads un autre agent`() {
        val view = partiesView(RENTAL_OFFER.copy(customerName = "Sandrine Eboa"), RENTAL, seller = null)

        assertEquals("un autre agent", view.parties[1].name)
        assertNull(view.parties[1].whatsappUrl)
    }

    @Test
    fun `the parties survive a failed listing read`() {
        val view = partiesView(RENTAL_OFFER.copy(customerName = "Sandrine Eboa"), null)

        assertNull(view.listing)
        assertEquals(3, view.parties.size)
        assertEquals("Mme Ngo Bassong", view.parties.first().name)
    }

    // #591: the offer page compares the frozen offer with the listing as read now.

    @Test
    fun `the offer page carries the listing's facts and asks`() {
        val view = OfferViews.of(RENTAL_OFFER, RENTAL, LOCATIONS, "Sandrine Eboa", FORMATTER)

        val listing = view.listing!!
        assertEquals(listOf("2 chambres", "Meublé"), listing.facts.map { it.value })
        assertEquals(
            listOf("Loyer demandé", "Avance demandée", "Caution demandée", "Durée du bail demandée"),
            listing.asks.map { it.label },
        )
        assertEquals(FORMATTER.money(300_000) + " / mois", listing.asks.first().value)
        assertEquals("3 mois", listing.asks[1].value)
        assertEquals("2 mois", listing.asks[2].value)
        assertEquals("12 mois", listing.asks[3].value)
        assertEquals("/listings/3012", listing.url)
    }

    @Test
    fun `a sale's asks are its price only`() {
        val view = OfferViews.of(SALE_OFFER, SALE, LOCATIONS, "Patrice Owona", FORMATTER)

        assertEquals(listOf("Prix demandé"), view.listing!!.asks.map { it.label })
        assertEquals(FORMATTER.money(250_000_000), view.listing!!.asks.single().value)
    }

    @Test
    fun `an unreadable listing leaves no listing view`() {
        val view = OfferViews.of(RENTAL_OFFER, null, emptyMap(), null, FORMATTER)

        assertNull(view.listing)
        assertEquals("Annonce n° 3012", view.listingTitle)
    }
}

package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.npc.ui.agent.AgentCardView
import com.wutsi.ndopify.npc.ui.common.OriginRules
import com.wutsi.ndopify.npc.ui.findproperty.FindPropertyRules
import com.wutsi.ndopify.npc.ui.listing.ListingViews
import com.wutsi.ndopify.npc.ui.mandate.MandateLabels
import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferSignatureDecision
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.OfferSummary
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.web.core.service.TenantFormatter

/**
 * Builds agent B's offer page and a listing mandate's *Offres reçues* thread from ndopify-server's offer(s).
 *
 * The page shows the offer's parties (#629), then the buyer's frozen terms in full amounts and the listing as read
 * now. The owner's answer adds its date, its reason and its *Précisions*; the dates list keeps the handoff, the
 * owner's decision, the refusal and the close. B follows the owner's answer and transmits a fallback offer (one
 * still with the listing's agent because the automatic hand-off failed); he never accepts for him and never edits
 * (an admin only reads). An ended listing mandate's page (`readOnly`, #779) is consult-only: it keeps its past/neutral
 * tags and never offers the transmission, while the active page is unchanged. The thread keeps the received offers
 * newest first, names the buyer, and leaves the next action to each match card's offer ([byMatch]). [section] null is
 * *unavailable*, never an empty thread. Both a card's and a thread row's link carry the listing mandate origin as
 * `back` (#765): *proposals-title* from [byMatch], *Offres reçues*' *offers-title* from [section].
 */
object ReceivedOfferViews {
    fun of(
        offer: Offer,
        listing: Listing?,
        locations: Map<Long, Location>,
        formatter: TenantFormatter,
        actor: Boolean,
        sellerAgent: AgentCardView? = null,
        buyerAgent: AgentCardView? = null,
        agentId: Long = -1,
        readOnly: Boolean = false,
    ): ReceivedOfferView {
        val sale = FindPropertyRules.isSale(offer.listingType)
        val buyer = offer.signatures.filter { it.role == OfferSignatureRole.BUYER }
        val buyerSignature = buyer.lastOrNull { it.decision == OfferSignatureDecision.SIGNED }
        val owner = offer.signatures.filter { it.role == OfferSignatureRole.OWNER }
        val ownerSignature = owner.lastOrNull { it.decision == OfferSignatureDecision.SIGNED }
        val ownerRefusal = owner.lastOrNull { it.decision == OfferSignatureDecision.REFUSED }
        // #520/#519: the accepted offer stays OWNER_APPROVED after the close or the fall-through; closedAt alone tells
        // the deal is over, closeReason which end it was.
        val ended = OfferRules.ended(offer.status, offer.closedAt)
        val fellThrough = OfferRules.fellThrough(offer.status, offer.closedAt, offer.closeReason)
        val closed = ended && !fellThrough
        return ReceivedOfferView(
            id = offer.id,
            number = offer.number,
            tag = tag(offer.status, closed, fellThrough, readOnly),
            state = when {
                fellThrough -> "sans-suite"
                closed -> "closed"
                else -> STATES[offer.status] ?: "other"
            },
            typeLabel = OfferRules.typeLabel(offer.listingType),
            sale = sale,
            listingTitle = listing?.let {
                ListingViews.label(it.propertyType, it.rooms, it.units, it.levels, it.listingType)
            } ?: "Annonce n° ${offer.listingId}",
            place = listing?.let { place(it, locations) },
            listingUrl = "/listings/${offer.listingId}",
            listingId = offer.listingId,
            customerName = offer.customerName.trim().ifEmpty { null },
            parties = OfferViews.parties(offer, sale, offer.customerName, sellerAgent, buyerAgent, agentId),
            terms = OfferViews.terms(offer, sale, formatter),
            documents = offer.documents.map { document -> OfferDocumentViews.of(document, formatter) },
            listing = listing?.let { OfferViews.listingView(it, formatter) },
            price = OfferRules.price(offer.price, formatter),
            buyerApprovedAt = buyerSignature?.let { formatter.date(it.decidedAt) },
            transmittedAt = offer.transmittedAt?.let { OfferViews.dateTime(it, formatter) },
            ownerDeadline = offer.ownerDeadline?.let { formatter.date(it) },
            ownerApprovedAt = ownerSignature?.let { formatter.date(it.decidedAt) },
            ownerRefusal = ownerRefusal?.let { OfferViews.refusalView(it, formatter) },
            closedAt = offer.closedAt?.let { OfferViews.dateTime(it, formatter) },
            closeReasonLabel = closeReasonLabel(offer.closeReason),
            fallThroughReasonLabel = if (fellThrough) OfferRules.fallThroughLabel(offer.fallThroughReason) else null,
            fallThroughComment = if (fellThrough) offer.fallThroughComment?.trim()?.ifEmpty { null } else null,
            transmittable = actor && !readOnly && offer.status == OfferStatus.WITH_AGENT,
            // A late offer reads EXPIRED from ndopify-server, so WITH_OWNER is before the owner's deadline.
            resendable = actor && !readOnly && offer.status == OfferStatus.WITH_OWNER,
            readOnly = readOnly,
        )
    }

    /**
     * The match cards' received offers, keyed by the match they came from: one entry per offer whose match id is above
     * 0, its match's newest offer (modified last, then the highest id), so that a closed offer followed by a new one
     * shows the new one. A match with no offer is simply absent; [transmittable] is the signed-in agent's ([mayAct])
     * offer with the listing's agent: an admin or an observer reads every card without the transmission.
     */
    fun byMatch(
        offers: List<OfferSummary>,
        listingMandateId: Long,
        formatter: TenantFormatter,
        mayAct: Boolean = true,
    ): Map<Long, ReceivedOfferCardView> =
        offers
            .filter { it.matchId > 0 }
            .groupBy { it.matchId }
            .mapValues { (_, ofMatch) ->
                val offer = ofMatch.maxWith(compareBy<OfferSummary> { it.modifiedAt.time }.thenBy { it.id })
                val fellThrough = OfferRules.fellThrough(offer.status, offer.closedAt, offer.closeReason)
                val closed = OfferRules.ended(offer.status, offer.closedAt) && !fellThrough
                ReceivedOfferCardView(
                    offerId = offer.id,
                    number = offer.number,
                    href = url(listingMandateId, offer.id, "proposals-title"),
                    price = OfferLabels.price(offer, formatter),
                    date = OfferLabels.date(offer, formatter),
                    tag = tag(offer.status, closed, fellThrough),
                    status = offer.status,
                    ended = OfferRules.ended(offer.status, offer.closedAt),
                    buyerName = offer.customerName.trim().ifEmpty { null },
                    transmittable = mayAct && offer.status == OfferStatus.WITH_AGENT,
                )
            }

    /**
     * The thread: the offers received on the listing mandate, newest first, each row a plain summary. [offers] null
     * is unavailable. The thread carries no next action and no acting input: the offer waiting for B sits on its match
     * card ([byMatch]).
     */
    fun section(
        offers: List<OfferSummary>?,
        listingMandate: Mandate,
        formatter: TenantFormatter,
    ): ReceivedOfferSectionView {
        if (offers == null) return ReceivedOfferSectionView(rows = emptyList(), unavailable = true)
        val rows = offers
            .sortedWith(compareByDescending<OfferSummary> { it.modifiedAt.time }.thenByDescending { it.id })
            .map { offer -> row(offer, listingMandate.id, formatter) }
        return ReceivedOfferSectionView(rows = rows, unavailable = false)
    }

    private fun row(offer: OfferSummary, listingMandateId: Long, formatter: TenantFormatter): ReceivedOfferRowView {
        val fellThrough = OfferRules.fellThrough(offer.status, offer.closedAt, offer.closeReason)
        val closed = OfferRules.ended(offer.status, offer.closedAt) && !fellThrough
        return ReceivedOfferRowView(
            id = offer.id,
            number = offer.number,
            href = url(listingMandateId, offer.id, "offers-title"),
            price = MandateLabels.price(offer.price, formatter),
            customerName = offer.customerName.trim().ifEmpty { null },
            tag = tag(offer.status, closed, fellThrough),
            dateLine = dateLine(offer, formatter),
            answer = when {
                fellThrough -> null
                offer.status == OfferStatus.OWNER_APPROVED -> if (offer.closedAt != null) {
                    "Le propriétaire a accepté : l'offre a été clôturée à son prix."
                } else {
                    "Le propriétaire a accepté : les deux mandats sont sous offre, l'annonce reste visible et visitable."
                }
                offer.status == OfferStatus.CLOSED_BY_ACCEPTANCE -> "Offre fermée par l'acceptation d'une autre offre."
                else -> null
            },
        )
    }

    private fun url(listingMandateId: Long, offerId: Long, anchor: String): String =
        OriginRules.withBack(
            "/mandates/$listingMandateId/offers-received/$offerId",
            OriginRules.mandate(listingMandateId, anchor),
        )

    private fun dateLine(offer: OfferSummary, formatter: TenantFormatter): String {
        val signed = offer.buyerSignedAt?.let { "accord de l'acheteur le " + formatter.date(it) }
        val changed = formatter.date(offer.modifiedAt)
        return when (offer.status) {
            OfferStatus.WITH_AGENT -> signed ?: "signée le $changed"
            OfferStatus.WITH_OWNER -> offer.ownerDeadline?.let { "réponse attendue avant le " + formatter.date(it) }
                ?: "transmise au propriétaire le $changed · réponse attendue"
            // #518: the owner let his deadline pass (a buyer-stage expiry is never B's to read)
            OfferStatus.EXPIRED -> offer.ownerDeadline?.let { "délai dépassé le " + formatter.date(it) }
                ?: "reçue le $changed"
            OfferStatus.OWNER_APPROVED -> {
                val ended = offer.closedAt?.let { formatter.date(it) }
                when {
                    OfferRules.fellThrough(offer.status, offer.closedAt, offer.closeReason) ->
                        "sans suite le " + (ended ?: changed) + " · " +
                            OfferRules.fallThroughLabel(offer.fallThroughReason)
                    ended != null -> "clôturée le $ended"
                    else -> "accord du propriétaire le " +
                        (offer.ownerDecidedAt?.let { formatter.date(it) } ?: changed)
                }
            }
            // The summary carries no reason: the row keeps the date, the reason stays on B's offer page.
            OfferStatus.OWNER_REFUSED -> "refus le " +
                (offer.ownerDecidedAt?.let { formatter.date(it) } ?: changed)
            OfferStatus.CLOSED_BY_ACCEPTANCE -> OfferLabels.closeReasonText(offer.closeReason) + " · fermée le " +
                (offer.closedAt?.let { formatter.date(it) } ?: changed)
            else -> "reçue le $changed"
        }
    }

    /**
     * B's badge ([OfferRules.receivedTag]): an offer with the listing's agent is B's next move (*À transmettre*,
     * warning), where A's thread reads *Chez l'agent du bien* (info); a closed deal reads *Clôturée* `success`
     * and a fallen-through one *Annulée* `error` (#629). On an ended mandate's read-only page (#779) a
     * `WITH_AGENT` offer reads *Non transmise* (neutral) and a `WITH_OWNER` one *Transmise* (info); every other
     * state keeps its label.
     */
    private fun tag(
        status: OfferStatus,
        closed: Boolean = false,
        fallThrough: Boolean = false,
        readOnly: Boolean = false,
    ): MandateRules.Tag = when {
        fallThrough -> OfferRules.tag(status, forListing = true, fallThrough = true)
        closed -> OfferRules.tag(status, forListing = true, closed = true)
        readOnly && status == OfferStatus.WITH_AGENT -> MandateRules.Tag("Non transmise", "neutral")
        readOnly && status == OfferStatus.WITH_OWNER -> MandateRules.Tag("Transmise", "info")
        else -> OfferRules.receivedTag(status)
    }

    private fun closeReasonLabel(reason: OfferCloseReason): String? = when (reason) {
        OfferCloseReason.BUYER_ACCEPTED_OTHER_OFFER -> "Votre client a accepté une autre offre"
        OfferCloseReason.OTHER_OFFER_ACCEPTED -> "Votre propriétaire a accepté une autre offre"
        else -> null
    }

    private fun place(listing: Listing, locations: Map<Long, Location>): String? =
        listOfNotNull(
            listing.neighborhoodId?.let { locations[it]?.name },
            locations[listing.cityId]?.name,
        ).joinToString(", ").ifEmpty { null }

    private val STATES: Map<OfferStatus, String> = mapOf(
        OfferStatus.WITH_AGENT to "to-send",
        OfferStatus.WITH_OWNER to "with-owner",
        OfferStatus.EXPIRED to "expired",
        OfferStatus.OWNER_APPROVED to "owner-approved",
        OfferStatus.OWNER_REFUSED to "owner-refused",
        OfferStatus.CLOSED_BY_ACCEPTANCE to "closed-by-acceptance",
    )
}

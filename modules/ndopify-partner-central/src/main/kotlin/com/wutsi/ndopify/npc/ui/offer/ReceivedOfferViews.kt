package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.npc.ui.agent.AgentCardView
import com.wutsi.ndopify.npc.ui.common.OriginRules
import com.wutsi.ndopify.npc.ui.findproperty.FindPropertyRules
import com.wutsi.ndopify.npc.ui.listing.ListingViews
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
 * Builds agent B's offer page and a listing mandate's received-offer card lines from ndopify-server's offer(s).
 *
 * The page shows the offer's parties (#629), then the buyer's frozen terms in full amounts and the listing as read
 * now. The owner's answer adds its date, its reason and its *Précisions*; the dates list keeps the handoff, the
 * owner's decision, the refusal and the close. B follows the owner's answer and transmits a fallback offer (one
 * still with the listing's agent because the automatic hand-off failed); he never accepts for him and never edits
 * (an admin only reads). An ended listing mandate's page (`readOnly`, #779) is consult-only: it keeps its past/neutral
 * tags and never offers the transmission, while the active page is unchanged. Each match card carries its Match's
 * newest Offer ([byMatch]); its link carries the listing mandate origin as `back` (#765), `#proposals-title`
 * (#596, #958).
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

    private fun url(listingMandateId: Long, offerId: Long, anchor: String): String =
        OriginRules.withBack(
            "/mandates/$listingMandateId/offers-received/$offerId",
            OriginRules.mandate(listingMandateId, anchor),
        )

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

package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.npc.ui.findproperty.FindPropertyRules
import com.wutsi.ndopify.npc.ui.listing.ListingViews
import com.wutsi.ndopify.npc.ui.mandate.MandateLabels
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
 * The page shows the buyer's frozen terms in full amounts, then one signature block per signed answer, in the server's
 * order and labelled for B (*L'acheteur*, *Votre propriétaire*). The owner's answer adds its date, its reason and its
 * *Précisions*; the dates list keeps the handoff, the owner's decision, the refusal and the close. B transmits an offer
 * with the listing's agent to the owner and relays the owner's refusal; he never accepts for him and never edits (an
 * admin only reads). The thread keeps the received offers newest first, names the buyer, and makes the newest offer
 * waiting for B its next action. [section] null is *unavailable*, never an empty thread.
 */
object ReceivedOfferViews {
    fun of(
        offer: Offer,
        listingMandateId: Long,
        listing: Listing?,
        locations: Map<Long, Location>,
        formatter: TenantFormatter,
        actor: Boolean,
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
            tag = tag(offer.status, fellThrough),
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
            terms = OfferViews.terms(offer, sale, formatter),
            documents = offer.documents.map { document -> OfferDocumentViews.of(document, formatter) },
            price = OfferRules.price(offer.price, formatter),
            signatures = offer.signatures
                .filter { it.decision == OfferSignatureDecision.SIGNED }
                .map { OfferViews.signatureView(it, formatter, roleLabel = signatureLabel(it.role)) },
            buyerApprovedAt = buyerSignature?.let { formatter.date(it.decidedAt) },
            transmittedAt = offer.transmittedAt?.let { OfferViews.dateTime(it, formatter) },
            ownerDeadline = offer.ownerDeadline?.let { formatter.date(it) },
            ownerApprovedAt = ownerSignature?.let { formatter.date(it.decidedAt) },
            ownerRefusal = ownerRefusal?.let { OfferViews.refusalView(it, formatter) },
            closedAt = offer.closedAt?.let { OfferViews.dateTime(it, formatter) },
            closeReasonLabel = closeReasonLabel(offer.closeReason),
            fallThroughReasonLabel = if (fellThrough) OfferRules.fallThroughLabel(offer.fallThroughReason) else null,
            fallThroughComment = if (fellThrough) offer.fallThroughComment?.trim()?.ifEmpty { null } else null,
            transmittable = actor && offer.status == OfferStatus.WITH_AGENT,
            relayable = actor && OfferViews.relayable(offer),
            listingMandateId = listingMandateId,
        )
    }

    /** B's labels: the reader is the listing's agent, so the buyer is *L'acheteur* and the owner *Votre propriétaire*. */
    private fun signatureLabel(role: OfferSignatureRole): String = when (role) {
        OfferSignatureRole.BUYER -> "L'acheteur"
        OfferSignatureRole.OWNER -> "Votre propriétaire"
        else -> "Signataire"
    }

    /**
     * The thread. [mayAct] is the signed-in agent's match with the listing mandate's agent: an admin or an observer
     * reads every row but gets no next action. Rows are always plain summaries; only the panel is gated.
     */
    fun section(
        offers: List<OfferSummary>?,
        listingMandate: Mandate,
        listing: Listing?,
        formatter: TenantFormatter,
        mayAct: Boolean = true,
    ): ReceivedOfferSectionView {
        if (offers == null) return ReceivedOfferSectionView(rows = emptyList(), unavailable = true)
        val rows = offers
            .sortedWith(compareByDescending<OfferSummary> { it.modifiedAt.time }.thenByDescending { it.id })
            .map { offer -> row(offer, listingMandate.id, formatter) }
        val next = offers
            .filter {
                mayAct &&
                    it.status == OfferStatus.WITH_AGENT &&
                    (listing == null || it.listingId == listing.id)
            }
            .maxWithOrNull(compareBy<OfferSummary> { it.modifiedAt.time }.thenBy { it.id })
            ?.let { ReceivedOfferNextView(it.id, it.number, url(listingMandate.id, it.id)) }
        return ReceivedOfferSectionView(rows = rows, unavailable = false, next = next)
    }

    private fun row(offer: OfferSummary, listingMandateId: Long, formatter: TenantFormatter): ReceivedOfferRowView {
        val fellThrough = OfferRules.fellThrough(offer.status, offer.closedAt, offer.closeReason)
        return ReceivedOfferRowView(
            id = offer.id,
            number = offer.number,
            href = url(listingMandateId, offer.id),
            price = MandateLabels.price(offer.price, formatter),
            customerName = offer.customerName.trim().ifEmpty { null },
            tag = tag(offer.status, fellThrough),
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

    private fun url(listingMandateId: Long, offerId: Long): String =
        "/mandates/$listingMandateId/offers-received/$offerId"

    private fun dateLine(offer: OfferSummary, formatter: TenantFormatter): String {
        val signed = offer.buyerSignedAt?.let { "accord de l'acheteur le " + formatter.date(it) }
        val changed = formatter.date(offer.modifiedAt)
        return when (offer.status) {
            OfferStatus.BUYER_SIGNED, OfferStatus.WITH_AGENT -> signed ?: "signée le $changed"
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
            OfferStatus.CLOSED_BY_ACCEPTANCE -> closeReasonText(offer.closeReason) + " · fermée le " +
                (offer.closedAt?.let { formatter.date(it) } ?: changed)
            else -> "reçue le $changed"
        }
    }

    /**
     * B's badge: an offer with the listing's agent is B's next move (*À transmettre*, warning), where A's thread
     * reads *Chez l'agent du bien* (info); every other status keeps the shared label.
     */
    private fun tag(
        status: OfferStatus,
        fallThrough: Boolean = false,
    ): com.wutsi.ndopify.npc.ui.mandate.MandateRules.Tag = when {
        fallThrough -> OfferRules.tag(status, forListing = true, fallThrough = true)
        status == OfferStatus.WITH_AGENT ->
            com.wutsi.ndopify.npc.ui.mandate.MandateRules.Tag("À transmettre", "warning")
        else -> OfferRules.tag(status, forListing = true)
    }

    private fun closeReasonText(reason: OfferCloseReason): String = when (reason) {
        OfferCloseReason.BUYER_ACCEPTED_OTHER_OFFER -> "votre client a accepté une autre offre"
        else -> "fermée par l'acceptation d'une autre offre"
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
        OfferStatus.BUYER_SIGNED to "buyer-signed",
        OfferStatus.WITH_AGENT to "to-send",
        OfferStatus.WITH_OWNER to "with-owner",
        OfferStatus.EXPIRED to "expired",
        OfferStatus.OWNER_APPROVED to "owner-approved",
        OfferStatus.OWNER_REFUSED to "owner-refused",
        OfferStatus.CLOSED_BY_ACCEPTANCE to "closed-by-acceptance",
    )
}

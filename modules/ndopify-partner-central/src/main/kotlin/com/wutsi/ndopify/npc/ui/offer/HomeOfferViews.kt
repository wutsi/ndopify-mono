package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.listing.dto.ListingSummary
import com.wutsi.ndopify.npc.ui.common.OriginRules
import com.wutsi.ndopify.npc.ui.mandate.MandateLabels
import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.OfferSummary
import com.wutsi.ndopify.offer.dto.SearchAgentOffersResponse
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.web.core.service.TenantFormatter

/**
 * Builds the Espace agent's offer cards from ndopify-server's home read. The server owns which offers the home may
 * see, including the ended-offer grace window; this model owns their order within each group and their words:
 * *Reçues* is ranked to forward (`WITH_AGENT`), to follow (`WITH_OWNER`), accepted (*sous offre*), then ended;
 * *Envoyées* is ranked to send (a draft), the own-inventory buyer-signed offer to transmit, accepted, the rest, then
 * ended — most recent first within a rank, with the live cards ahead of every ended card. A received ended card is
 * kept only for the outcomes the listing's agent received (owner-stage expiry, owner refusal, competing closure and
 * an ended accepted deal); a buyer refusal, a withdrawal or a buyer-stage expiry stays off *Reçues*. Each card's link
 * carries the home's Offres origin ([OriginRules.HOME_OFFERS]) so the offer page returns there (#765).
 */
object HomeOfferViews {
    private const val ENDED_RANK = 4

    fun of(
        response: SearchAgentOffersResponse,
        listings: Map<Long, ListingSummary>,
        locations: Map<Long, Location>,
        agentId: Long,
        formatter: TenantFormatter,
    ): HomeOffersView {
        val received = response.received
            .mapNotNull { offer -> receivedRank(offer)?.let { it to offer } }
            .sortedWith(rankOrder)
            .map { (_, offer) -> receivedCard(offer, listings, locations, formatter) }
        val sent = response.sent
            .mapNotNull { offer -> sentRank(offer, listings, agentId)?.let { it to offer } }
            .sortedWith(rankOrder)
            .map { (_, offer) -> sentCard(offer, listings, locations, agentId, formatter) }
        return HomeOffersView(received = received, sent = sent)
    }

    // Rank first, then the most recent offer (its last change, then its id as the tie-break).
    private val rankOrder = compareBy<Pair<Int, OfferSummary>> { it.first }
        .thenByDescending { it.second.modifiedAt.time }
        .thenByDescending { it.second.id }

    private val ENDED = setOf(
        OfferStatus.BUYER_REFUSED,
        OfferStatus.OWNER_REFUSED,
        OfferStatus.WITHDRAWN,
        OfferStatus.EXPIRED,
        OfferStatus.CLOSED_BY_ACCEPTANCE,
    )

    private fun ended(offer: OfferSummary): Boolean =
        OfferRules.ended(offer.status, offer.closedAt) || offer.status in ENDED

    private fun receivedRank(offer: OfferSummary): Int? = when {
        ended(offer) -> when {
            offer.status == OfferStatus.EXPIRED ->
                if (offer.ownerDeadline != null) ENDED_RANK else null
            offer.status == OfferStatus.OWNER_REFUSED || offer.status == OfferStatus.CLOSED_BY_ACCEPTANCE ->
                ENDED_RANK
            OfferRules.ended(offer.status, offer.closedAt) -> ENDED_RANK
            else -> null
        }
        offer.status == OfferStatus.WITH_AGENT -> 0
        offer.status == OfferStatus.WITH_OWNER -> 1
        offer.status == OfferStatus.OWNER_APPROVED -> 2
        else -> null
    }

    private fun sentRank(
        offer: OfferSummary,
        listings: Map<Long, ListingSummary>,
        agentId: Long,
    ): Int? = when {
        ended(offer) -> ENDED_RANK
        offer.status == OfferStatus.DRAFT -> 0
        offer.status == OfferStatus.BUYER_SIGNED ->
            if (isOwnInventory(offer, listings, agentId)) 1 else 3
        offer.status == OfferStatus.OWNER_APPROVED -> 2
        offer.status == OfferStatus.AWAITING_BUYER ||
            offer.status == OfferStatus.WITH_AGENT ||
            offer.status == OfferStatus.WITH_OWNER -> 3
        else -> null
    }

    /** The offer's listing is the agent's own: the signed offer is his to transmit, not to forward to another agent. */
    private fun isOwnInventory(
        offer: OfferSummary,
        listings: Map<Long, ListingSummary>,
        agentId: Long,
    ): Boolean = listings[offer.listingId]?.agentId == agentId

    private fun receivedCard(
        offer: OfferSummary,
        listings: Map<Long, ListingSummary>,
        locations: Map<Long, Location>,
        formatter: TenantFormatter,
    ): HomeOfferView {
        val listing = listings[offer.listingId]
        return HomeOfferView(
            id = offer.id,
            href = OriginRules.withBack(
                listing?.let { "/mandates/${it.mandateId}/offers-received/${offer.id}" } ?: "/offers/${offer.id}",
                OriginRules.HOME_OFFERS,
            ),
            title = title(offer, formatter),
            tag = tag(offer, received = true),
            facts = receivedFacts(offer, formatter),
            context = context(offer, listing, locations, received = true),
        )
    }

    private fun sentCard(
        offer: OfferSummary,
        listings: Map<Long, ListingSummary>,
        locations: Map<Long, Location>,
        agentId: Long,
        formatter: TenantFormatter,
    ): HomeOfferView {
        val listing = listings[offer.listingId]
        return HomeOfferView(
            id = offer.id,
            href = OriginRules.withBack("/offers/${offer.id}", OriginRules.HOME_OFFERS),
            title = title(offer, formatter),
            tag = tag(offer, received = false),
            facts = sentFacts(offer, listing, agentId, formatter),
            context = context(offer, listing, locations, received = false),
        )
    }

    private fun tag(offer: OfferSummary, received: Boolean): MandateRules.Tag {
        val fellThrough = OfferRules.fellThrough(offer.status, offer.closedAt, offer.closeReason)
        val closed = OfferRules.ended(offer.status, offer.closedAt) && !fellThrough
        return when {
            fellThrough -> OfferRules.tag(offer.status, forListing = received, fallThrough = true)
            closed -> OfferRules.tag(offer.status, forListing = received, closed = true)
            received -> OfferRules.receivedTag(offer.status)
            else -> OfferRules.tag(offer.status)
        }
    }

    private fun title(offer: OfferSummary, formatter: TenantFormatter): String =
        "Offre n° ${offer.number} · ${MandateLabels.price(offer.price, formatter)}"

    private fun context(
        offer: OfferSummary,
        listing: ListingSummary?,
        locations: Map<Long, Location>,
        received: Boolean,
    ): String {
        val buyer = offer.customerName.trim().ifEmpty { if (received) "Un acheteur" else "Votre client" }
        val property = listing?.let {
            listOfNotNull(
                it.propertyType?.let { type -> MandateLabels.PROPERTY_TYPE_LABELS[type] },
                it.neighborhoodId?.let { id -> locations[id]?.name },
            )
        }.orEmpty()
        return (listOf(buyer) + property).joinToString(" · ")
    }

    private fun receivedFacts(offer: OfferSummary, formatter: TenantFormatter): String {
        val changed = formatter.date(offer.modifiedAt)
        val fellThrough = OfferRules.fellThrough(offer.status, offer.closedAt, offer.closeReason)
        val closed = OfferRules.ended(offer.status, offer.closedAt) && !fellThrough
        return when {
            fellThrough -> "sans suite le " + formatter.date(offer.closedAt ?: offer.modifiedAt) +
                " · " + OfferRules.fallThroughLabel(offer.fallThroughReason)
            closed -> "clôturée le " + formatter.date(offer.closedAt ?: offer.modifiedAt)
            offer.status == OfferStatus.EXPIRED ->
                "expirée le " + formatter.date(offer.ownerDeadline ?: offer.deadline ?: offer.modifiedAt)
            offer.status == OfferStatus.OWNER_REFUSED ->
                "refus le " + formatter.date(offer.ownerDecidedAt ?: offer.modifiedAt)
            offer.status == OfferStatus.CLOSED_BY_ACCEPTANCE ->
                OfferLabels.closeReasonText(offer.closeReason) + " · fermée le " +
                    formatter.date(offer.closedAt ?: offer.modifiedAt)
            offer.status == OfferStatus.WITH_AGENT ->
                offer.buyerSignedAt?.let { "accord de l'acheteur le " + formatter.date(it) } ?: "signée le $changed"
            offer.status == OfferStatus.WITH_OWNER ->
                offer.ownerDeadline?.let { "réponse attendue avant le " + formatter.date(it) }
                    ?: "transmise au propriétaire le $changed · réponse attendue"
            offer.status == OfferStatus.OWNER_APPROVED ->
                "acceptée le " + formatter.date(offer.ownerDecidedAt ?: offer.modifiedAt) + " · sous offre"
            else -> "modifiée le $changed"
        }
    }

    private fun sentFacts(
        offer: OfferSummary,
        listing: ListingSummary?,
        agentId: Long,
        formatter: TenantFormatter,
    ): String {
        val changed = formatter.date(offer.modifiedAt)
        val fellThrough = OfferRules.fellThrough(offer.status, offer.closedAt, offer.closeReason)
        val closed = OfferRules.ended(offer.status, offer.closedAt) && !fellThrough
        return when {
            fellThrough -> "Sans suite le " + formatter.date(offer.closedAt ?: offer.modifiedAt)
            closed -> "clôturée le " + formatter.date(offer.closedAt ?: offer.modifiedAt)
            offer.status == OfferStatus.BUYER_REFUSED -> "refusée le " + formatter.date(offer.modifiedAt)
            offer.status == OfferStatus.EXPIRED ->
                "expirée le " + formatter.date(offer.ownerDeadline ?: offer.deadline ?: offer.modifiedAt)
            offer.status == OfferStatus.WITHDRAWN -> "retirée le " + formatter.date(offer.modifiedAt)
            offer.status == OfferStatus.OWNER_REFUSED ->
                "refusée le " + formatter.date(offer.ownerDecidedAt ?: offer.modifiedAt)
            offer.status == OfferStatus.CLOSED_BY_ACCEPTANCE ->
                "fermée le " + formatter.date(offer.closedAt ?: offer.modifiedAt)
            offer.status == OfferStatus.DRAFT -> "à envoyer à votre client · brouillon du " + formatter.date(offer.createdAt)
            offer.status == OfferStatus.AWAITING_BUYER -> "envoyée au client le $changed"
            offer.status == OfferStatus.BUYER_SIGNED -> {
                val signed = "accord de l'acheteur le " + formatter.date(offer.buyerSignedAt ?: offer.modifiedAt)
                // Another agent's listing: the offer still has to reach him. Own inventory (or an unread listing)
                // carries no such suffix: the agent transmits it himself, from the offer page.
                if (listing != null && listing.agentId != agentId) {
                    "$signed · à envoyer à l'agent du bien"
                } else {
                    signed
                }
            }
            offer.status == OfferStatus.WITH_AGENT -> "envoyée à l'agent du bien le $changed"
            offer.status == OfferStatus.WITH_OWNER ->
                offer.ownerDeadline?.let { "réponse du propriétaire attendue avant le " + formatter.date(it) }
                    ?: "transmise au propriétaire le $changed · réponse attendue"
            offer.status == OfferStatus.OWNER_APPROVED ->
                "acceptée le " + formatter.date(offer.ownerDecidedAt ?: offer.modifiedAt) + " · sous offre"
            else -> "modifiée le $changed"
        }
    }
}

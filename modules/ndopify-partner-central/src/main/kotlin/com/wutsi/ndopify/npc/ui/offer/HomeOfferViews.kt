package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.listing.dto.ListingSummary
import com.wutsi.ndopify.npc.ui.mandate.MandateLabels
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.OfferSummary
import com.wutsi.ndopify.offer.dto.SearchAgentOffersResponse
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.web.core.service.TenantFormatter

/**
 * Builds the Espace agent's live offer cards from ndopify-server's home read. The server owns which offers the home
 * may see (live only); this model owns their order within each group and their words: *Reçues* is ranked to forward
 * (`WITH_AGENT`), to follow (`WITH_OWNER`), then accepted (*sous offre*); *Envoyées* is ranked to send (a draft),
 * the own-inventory buyer-signed offer to transmit, then accepted, then the rest — most recent first within a rank.
 * An ended offer (refused, withdrawn, expired, closed, or an accepted deal that ended) never renders a card.
 */
object HomeOfferViews {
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

    private fun live(offer: OfferSummary): Boolean =
        !OfferRules.ended(offer.status, offer.closedAt)

    private fun receivedRank(offer: OfferSummary): Int? {
        if (!live(offer)) return null
        return when (offer.status) {
            OfferStatus.WITH_AGENT -> 0
            OfferStatus.WITH_OWNER -> 1
            OfferStatus.OWNER_APPROVED -> 2
            else -> null
        }
    }

    private fun sentRank(
        offer: OfferSummary,
        listings: Map<Long, ListingSummary>,
        agentId: Long,
    ): Int? {
        if (!live(offer)) return null
        return when (offer.status) {
            OfferStatus.DRAFT -> 0
            OfferStatus.BUYER_SIGNED ->
                if (isOwnInventory(offer, listings, agentId)) 1 else 3
            OfferStatus.OWNER_APPROVED -> 2
            OfferStatus.AWAITING_BUYER,
            OfferStatus.WITH_AGENT,
            OfferStatus.WITH_OWNER -> 3
            else -> null
        }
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
            href = listing?.let { "/mandates/${it.mandateId}/offers-received/${offer.id}" } ?: "/offers/${offer.id}",
            title = title(offer, formatter),
            tag = OfferRules.receivedTag(offer.status),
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
            href = "/offers/${offer.id}",
            title = title(offer, formatter),
            tag = OfferRules.tag(offer.status),
            facts = sentFacts(offer, listing, agentId, formatter),
            context = context(offer, listing, locations, received = false),
        )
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
        return when (offer.status) {
            OfferStatus.WITH_AGENT ->
                offer.buyerSignedAt?.let { "accord de l'acheteur le " + formatter.date(it) } ?: "signée le $changed"
            OfferStatus.WITH_OWNER ->
                offer.ownerDeadline?.let { "réponse attendue avant le " + formatter.date(it) }
                    ?: "transmise au propriétaire le $changed · réponse attendue"
            OfferStatus.OWNER_APPROVED ->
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
        return when (offer.status) {
            OfferStatus.DRAFT -> "à envoyer à votre client · brouillon du " + formatter.date(offer.createdAt)
            OfferStatus.AWAITING_BUYER -> "envoyée au client le $changed"
            OfferStatus.BUYER_SIGNED -> {
                val signed = "accord de l'acheteur le " + formatter.date(offer.buyerSignedAt ?: offer.modifiedAt)
                // Another agent's listing: the offer still has to reach him. Own inventory (or an unread listing)
                // carries no such suffix: the agent transmits it himself, from the offer page.
                if (listing != null && listing.agentId != agentId) {
                    "$signed · à envoyer à l'agent du bien"
                } else {
                    signed
                }
            }
            OfferStatus.WITH_AGENT -> "envoyée à l'agent du bien le $changed"
            OfferStatus.WITH_OWNER ->
                offer.ownerDeadline?.let { "réponse du propriétaire attendue avant le " + formatter.date(it) }
                    ?: "transmise au propriétaire le $changed · réponse attendue"
            OfferStatus.OWNER_APPROVED ->
                "acceptée le " + formatter.date(offer.ownerDecidedAt ?: offer.modifiedAt) + " · sous offre"
            else -> "modifiée le $changed"
        }
    }
}

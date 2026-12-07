package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.listing.dto.ListingSummary
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.npc.ui.listing.ListingViews
import com.wutsi.ndopify.npc.ui.mandate.MandateLabels
import com.wutsi.ndopify.offer.dto.OfferCloseReason
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.offer.dto.OfferSummary
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.web.core.service.TenantFormatter

/**
 * Builds the mandate page's *Offres* thread from ndopify-server's summaries, newest first. The short price is the row's
 * link text, the badge is [OfferRules.tag], the date line names the step the offer is at, and the property's label and place come from the
 * page's one listings read: a listing that can't be read leaves them out. [offers] null is [MandateOfferSectionView.unavailable],
 * never an empty thread.
 */
object MandateOfferViews {
    fun section(
        mandate: Mandate,
        offers: List<OfferSummary>?,
        listings: Map<Long, ListingSummary>,
        locations: Map<Long, Location>,
        formatter: TenantFormatter,
    ): MandateOfferSectionView {
        if (offers == null) return MandateOfferSectionView(rows = emptyList(), unavailable = true)
        val rows = offers
            .sortedWith(compareByDescending<OfferSummary> { it.createdAt.time }.thenByDescending { it.id })
            .map { offer ->
                val listing = listings[offer.listingId]
                MandateOfferRowView(
                    id = offer.id,
                    number = offer.number,
                    price = MandateLabels.price(offer.price, formatter),
                    tag = OfferRules.tag(offer.status, fallThrough = fellThrough(offer)),
                    dateLine = dateLine(offer, formatter),
                    title = listing?.let {
                        ListingViews.label(it.propertyType, it.rooms, it.units, it.levels, it.listingType)
                    },
                    place = listing?.let { place(it, locations) },
                    listingId = offer.listingId,
                )
            }
        return MandateOfferSectionView(rows = rows, unavailable = false)
    }

    // A summary carries no send nor withdrawal date: its last change (modifiedAt) is the date of the step it is at,
    // unless the summary carries that step's own date (the owner's answer, the closure). The deadline is a date only.
    private fun dateLine(offer: OfferSummary, formatter: TenantFormatter): String {
        val changed = formatter.date(offer.modifiedAt)
        val deadline = offer.deadline?.let { formatter.date(it) }
        val decided = offer.ownerDecidedAt?.let { formatter.date(it) } ?: changed
        val closed = offer.closedAt?.let { formatter.date(it) } ?: changed
        if (fellThrough(offer)) {
            return "Sans suite le $closed · ${OfferRules.fallThroughLabel(offer.fallThroughReason)}"
        }
        return when (offer.status) {
            OfferStatus.DRAFT -> "Créée le ${formatter.date(offer.createdAt)} · à finir ou à supprimer"
            OfferStatus.AWAITING_BUYER ->
                "Envoyée le $changed" + (deadline?.let { " · à signer avant le $it" } ?: "")
            OfferStatus.BUYER_SIGNED -> "Signée le $changed"
            OfferStatus.BUYER_REFUSED -> "Refusée le $changed"
            OfferStatus.WITHDRAWN -> "Retirée le $changed"
            OfferStatus.EXPIRED -> offer.ownerDeadline?.let { "Délai dépassé le " + formatter.date(it) }
                ?: deadline?.let { "Non signée avant le $it" } ?: "Expirée le $changed"
            OfferStatus.WITH_AGENT -> "Envoyée à l'agent du bien le $changed"
            OfferStatus.WITH_OWNER -> "Transmise au propriétaire le $changed" +
                (offer.ownerDeadline?.let { " · réponse attendue avant le " + formatter.date(it) }
                    ?: " · réponse attendue")
            OfferStatus.OWNER_APPROVED -> "Accord du propriétaire le $decided"
            OfferStatus.OWNER_REFUSED -> "Refusée le $decided"
            OfferStatus.CLOSED_BY_ACCEPTANCE -> when (offer.closeReason) {
                OfferCloseReason.BUYER_ACCEPTED_OTHER_OFFER ->
                    "Votre client a accepté une autre offre · fermée le $closed"

                else -> "Une autre offre a été acceptée · fermée le $closed"
            }

            else -> "Créée le ${formatter.date(offer.createdAt)}"
        }
    }

    private fun fellThrough(offer: OfferSummary): Boolean =
        OfferRules.fellThrough(offer.status, offer.closedAt, offer.closeReason)

    private fun place(listing: ListingSummary, locations: Map<Long, Location>): String? =
        listOfNotNull(
            listing.neighborhoodId?.let { locations[it]?.name },
            locations[listing.cityId]?.name,
        ).joinToString(", ").ifEmpty { null }
}

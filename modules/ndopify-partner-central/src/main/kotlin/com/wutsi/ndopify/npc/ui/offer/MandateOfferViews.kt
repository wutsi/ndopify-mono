package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.listing.dto.ListingSummary
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.npc.ui.listing.ListingViews
import com.wutsi.ndopify.npc.ui.mandate.MandateLabels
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
                    tag = OfferRules.tag(offer.status),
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

    // A summary carries no send, answer nor withdrawal date: its last change (modifiedAt) is the date of the step it
    // is at. The deadline is a date only.
    private fun dateLine(offer: OfferSummary, formatter: TenantFormatter): String {
        val changed = formatter.date(offer.modifiedAt)
        val deadline = offer.deadline?.let { formatter.date(it) }
        return when (offer.status) {
            OfferStatus.DRAFT -> "Créée le ${formatter.date(offer.createdAt)} · à finir ou à supprimer"
            OfferStatus.AWAITING_BUYER ->
                "Envoyée le $changed" + (deadline?.let { " · à signer avant le $it" } ?: "")
            OfferStatus.BUYER_SIGNED -> "Signée le $changed"
            OfferStatus.BUYER_REFUSED -> "Refusée le $changed"
            OfferStatus.WITHDRAWN -> "Retirée le $changed"
            OfferStatus.EXPIRED -> deadline?.let { "Non signée avant le $it" } ?: "Expirée le $changed"
            else -> "Créée le ${formatter.date(offer.createdAt)}"
        }
    }

    private fun place(listing: ListingSummary, locations: Map<Long, Location>): String? =
        listOfNotNull(
            listing.neighborhoodId?.let { locations[it]?.name },
            locations[listing.cityId]?.name,
        ).joinToString(", ").ifEmpty { null }
}

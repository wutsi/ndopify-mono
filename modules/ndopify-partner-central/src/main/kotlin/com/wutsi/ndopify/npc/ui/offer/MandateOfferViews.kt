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
 * link text, the badge is [OfferRules.tag] (`Brouillon` is `neutral`) and the property's label and place come from the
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

    private fun dateLine(offer: OfferSummary, formatter: TenantFormatter): String {
        val created = "Créée le ${formatter.date(offer.createdAt)}"
        return if (offer.status == OfferStatus.DRAFT) "$created · à finir ou à supprimer" else created
    }

    private fun place(listing: ListingSummary, locations: Map<Long, Location>): String? =
        listOfNotNull(
            listing.neighborhoodId?.let { locations[it]?.name },
            locations[listing.cityId]?.name,
        ).joinToString(", ").ifEmpty { null }
}

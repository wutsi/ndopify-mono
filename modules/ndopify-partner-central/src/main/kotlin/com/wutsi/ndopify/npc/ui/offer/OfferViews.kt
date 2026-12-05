package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.npc.ui.common.ReviewRowView
import com.wutsi.ndopify.npc.ui.findproperty.FindPropertyRules
import com.wutsi.ndopify.npc.ui.listing.ListingViews
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.web.core.service.TenantFormatter

/**
 * Builds a draft offer's page from ndopify-server's [Offer]. The property [listing] is secondary: when it can't be read
 * the property line keeps the offer's listing number, and the customer name simply goes out. A draft alone is
 * editable and deletable; the sheet shows its terms and the figures of its announced documents.
 */
object OfferViews {
    fun of(
        offer: Offer,
        listing: Listing?,
        locations: Map<Long, Location>,
        customerName: String?,
        formatter: TenantFormatter,
    ): OfferView {
        val sale = FindPropertyRules.isSale(offer.listingType)
        return OfferView(
            id = offer.id,
            number = offer.number,
            tag = OfferRules.tag(offer.status),
            typeLabel = OfferRules.typeLabel(offer.listingType),
            listingTitle = listing?.let {
                ListingViews.label(it.propertyType, it.rooms, it.units, it.levels, it.listingType)
            } ?: "Annonce n° ${offer.listingId}",
            place = listing?.let { place(it, locations) },
            listingUrl = "/listings/${offer.listingId}",
            terms = terms(offer, sale, formatter),
            documents = offer.documents.map { document -> OfferDocumentViews.of(document, formatter) },
            createdAt = formatter.date(offer.createdAt),
            customerName = customerName,
            editable = offer.status == OfferStatus.DRAFT,
            deletable = offer.status == OfferStatus.DRAFT,
            mandateId = offer.mandateId,
        )
    }

    private fun terms(offer: Offer, sale: Boolean, formatter: TenantFormatter): List<ReviewRowView> {
        val comment = offer.comment?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { ReviewRowView("Commentaire", it, multiline = true) }
        return if (sale) {
            listOfNotNull(
                ReviewRowView("Prix", OfferRules.price(offer.price, formatter)),
                offer.earnestMoney?.takeIf { it.amount > 0 }
                    ?.let { ReviewRowView("Arrhes", OfferRules.price(it, formatter)) },
                comment,
            )
        } else {
            listOfNotNull(
                ReviewRowView("Loyer mensuel", OfferRules.price(offer.price, formatter)),
                offer.advanceRent?.let { ReviewRowView("Avance", months(it)) },
                offer.securityDeposit?.let { ReviewRowView("Caution", months(it)) },
                offer.leaseTerm?.let { ReviewRowView("Durée du bail", "$it mois") },
                comment,
            )
        }
    }

    private fun place(listing: Listing, locations: Map<Long, Location>): String? =
        listOfNotNull(
            listing.neighborhoodId?.let { locations[it]?.name },
            locations[listing.cityId]?.name,
        ).joinToString(", ").ifEmpty { null }

    private fun months(value: Int): String = if (value == 0) "Aucune" else "$value mois"
}

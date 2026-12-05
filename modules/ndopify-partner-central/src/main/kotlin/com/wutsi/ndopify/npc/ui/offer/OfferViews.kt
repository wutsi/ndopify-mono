package com.wutsi.ndopify.npc.ui.offer

import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.npc.ui.common.ReviewRowView
import com.wutsi.ndopify.npc.ui.findproperty.FindPropertyRules
import com.wutsi.ndopify.npc.ui.listing.ListingViews
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.refdata.dto.Location
import com.wutsi.ndopify.refdata.dto.Money
import com.wutsi.ndopify.web.core.service.TenantFormatter

/**
 * The offer form's fixed property: its label, its place, the link to the listing and the price the listing asks.
 * When the listing can't be read, [title] keeps its number, [linked] is false and the price is unknown.
 */
data class OfferPropertyView(
    val title: String,
    val place: String?,
    val listingId: Long,
    /** True when the listing could be read: its number is then a link to it. */
    val linked: Boolean,
    /** The listing's asked price in full, with " / mois" for a rental; null when the listing can't be read. */
    val askedPrice: String?,
) {
    /** "Appartement meublé 2 chambres · Bonapriso, Douala". */
    val label: String get() = listOfNotNull(title, place).joinToString(" · ")
}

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
            listingId = offer.listingId,
            terms = terms(offer, sale, formatter),
            documents = offer.documents.map { document -> OfferDocumentViews.of(document, formatter) },
            createdAt = formatter.date(offer.createdAt),
            customerName = customerName,
            editable = offer.status == OfferStatus.DRAFT,
            deletable = offer.status == OfferStatus.DRAFT,
            mandateId = offer.mandateId,
        )
    }

    /** The form's fixed property from the match's listing. */
    fun property(
        listing: Listing,
        locations: Map<Long, Location>,
        formatter: TenantFormatter,
    ): OfferPropertyView = property(listing, listing.id, locations, formatter)

    /**
     * The form's property, [listing] null when it can't be read: the line then keeps the offer's listing number and
     * states no price. A rental's asked price reads "300 000 FCFA / mois", a sale's "250 000 000 FCFA".
     */
    fun property(
        listing: Listing?,
        listingId: Long,
        locations: Map<Long, Location>,
        formatter: TenantFormatter,
    ): OfferPropertyView {
        if (listing == null) {
            return OfferPropertyView(
                title = "Annonce n° $listingId",
                place = null,
                listingId = listingId,
                linked = false,
                askedPrice = null,
            )
        }
        val price = if (listing.price > 0) {
            OfferRules.price(Money(listing.price, listing.currencyCode, listing.pricePeriodicityType), formatter)
        } else {
            null
        }
        return OfferPropertyView(
            title = ListingViews.label(
                listing.propertyType,
                listing.rooms,
                listing.units,
                listing.levels,
                listing.listingType,
            ),
            place = place(listing, locations),
            listingId = listing.id,
            linked = true,
            askedPrice = price,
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

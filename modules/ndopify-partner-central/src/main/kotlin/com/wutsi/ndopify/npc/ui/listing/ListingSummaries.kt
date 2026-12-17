package com.wutsi.ndopify.npc.ui.listing

import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingSummary

/**
 * Maps a full [Listing] read (a closed listing the signed-in agent may read, #731) to the [ListingSummary] the
 * mandate page's match cards read. Only the summary fields are carried; a field [ListingSummary] has no equivalent
 * for is left at its default.
 */
object ListingSummaries {
    fun of(listing: Listing): ListingSummary =
        ListingSummary(
            id = listing.id,
            mandateId = listing.mandateId,
            agentId = listing.agentId,
            heroImageId = listing.heroImageId,
            propertyCategory = listing.propertyCategory,
            listingType = listing.listingType,
            status = listing.status,
            underOffer = listing.underOffer,
            cityId = listing.cityId,
            neighborhoodId = listing.neighborhoodId,
            propertyType = listing.propertyType,
            furnitureType = listing.furnitureType,
            rooms = listing.rooms,
            bathrooms = listing.bathrooms,
            area = listing.area,
            levels = listing.levels,
            units = listing.units,
            price = listing.price,
            currencyCode = listing.currencyCode,
            pricePeriodicityType = listing.pricePeriodicityType,
            availableFrom = listing.availableFrom,
            leaseTerm = listing.leaseTerm,
            title = listing.title,
            summary = listing.summary,
            url = listing.url,
            createdAt = listing.createdAt,
            modifiedAt = listing.modifiedAt,
            publishedAt = listing.publishedAt,
            closedAt = listing.closedAt,
        )
}

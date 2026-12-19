package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.demo.world.DemoListings
import com.wutsi.ndopify.demo.world.DemoTenant
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

/**
 * The public site's listing URLs, `GET /demo/public-listings`, for `demo.sh web` to print: the site has no page that
 * lists listings, so the world is their only source. Plain text, one line per listing a visitor may read
 * ([ListingAccess.PUBLIC_STATUSES]) in id order, `<state> <public portal URL><listing url>`, where the state is the
 * one the site shows: `rental`, `sale`, `under-offer`, `sold` or `rented`. Demo-only and public, as the sign-in link.
 */
@RestController
class DemoPublicListingEndpoints(private val world: DemoListings) {
    @GetMapping("/demo/public-listings", produces = [MediaType.TEXT_PLAIN_VALUE])
    fun publicListings(): String =
        world.listings
            .filter { it.status in ListingAccess.PUBLIC_STATUSES }
            .sortedBy { it.id }
            .joinToString(separator = "") { "${state(it)} ${DemoTenant.PUBLIC_PORTAL_URL}${it.url}\n" }

    private fun state(listing: Listing): String = when {
        listing.status == ListingStatus.SOLD -> "sold"
        listing.status == ListingStatus.RENTED -> "rented"
        listing.underOffer -> "under-offer"
        listing.listingType == ListingType.SALE -> "sale"
        else -> "rental"
    }
}

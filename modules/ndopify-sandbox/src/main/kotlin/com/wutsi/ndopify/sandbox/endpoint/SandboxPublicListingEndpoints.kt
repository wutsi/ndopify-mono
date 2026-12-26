package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.ListingType
import com.wutsi.ndopify.sandbox.world.SandboxListings
import com.wutsi.ndopify.sandbox.world.SandboxTenant
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

/**
 * The public site's listing URLs, `GET /sandbox/public-listings`, for `sandbox.sh web` to print: the site has no page that
 * lists listings, so the world is their only source. Plain text, one line per listing a visitor may read
 * ([ListingAccess.PUBLIC_STATUSES]) in id order, `<state> <public portal URL><listing url>`, where the state is the
 * one the site shows: `rental`, `sale`, `under-offer`, `sold` or `rented`. Sandbox-only and public, as the sign-in link.
 */
@RestController
class SandboxPublicListingEndpoints(private val world: SandboxListings) {
    @GetMapping("/sandbox/public-listings", produces = [MediaType.TEXT_PLAIN_VALUE])
    fun publicListings(): String =
        world.listings
            .filter { it.status in ListingAccess.PUBLIC_STATUSES }
            .sortedBy { it.id }
            .joinToString(separator = "") { "${state(it)} ${SandboxTenant.PUBLIC_PORTAL_URL}${it.url}\n" }

    private fun state(listing: Listing): String = when {
        listing.status == ListingStatus.SOLD -> "sold"
        listing.status == ListingStatus.RENTED -> "rented"
        listing.underOffer -> "under-offer"
        listing.listingType == ListingType.SALE -> "sale"
        else -> "rental"
    }
}

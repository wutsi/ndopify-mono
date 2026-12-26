package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.listing.dto.ImageStatus
import com.wutsi.ndopify.listing.dto.Listing
import com.wutsi.ndopify.listing.dto.ListingImage
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.listing.dto.SearchListingImageRequest
import com.wutsi.ndopify.listing.dto.SearchListingRequest
import com.wutsi.ndopify.sandbox.world.SandboxListings
import org.springframework.stereotype.Component

/**
 * Who may read the world's listings: the server's `ListingAccessService`, copied, for the signed-in persona.
 * - a PUBLISHED, SOLD or RENTED listing: anyone signed in, with its VERIFIED photos only and without its exact
 *   location (`accessDirections`, `latitude`, `longitude`) for anyone but its agent;
 * - any other status (a DRAFT to fix): its agent only, `404 LISTING_NOT_FOUND` for anyone else — not a `403`, so that
 *   the answer does not tell the listing exists;
 * - a search: the persona's own listings as asked when `agent-id` is its own agent id, anything else restricted to
 *   PUBLISHED whatever `status` asks, so that `agent-id` sent by another persona never reveals a draft;
 * - who a listing interests (its stats, its matches): its agent only, `403 HTTP_ACCESS_DENIED` (`ensureIsAgent`).
 *
 * A persona with no agent (the contract party) reads as any non-agent caller: the PUBLISHED listings, without their
 * exact location, as the e-signature portal's offer page reads its property line. So does an anonymous visitor of the
 * public site, on the optional-token routes of `SandboxAuthenticationFilter`: a draft is a `404`, photos VERIFIED only.
 */
@Component
class ListingAccess(
    private val mandateAccess: MandateAccess,
    private val world: SandboxListings,
) {
    companion object {
        val PUBLIC_STATUSES = setOf(ListingStatus.PUBLISHED, ListingStatus.SOLD, ListingStatus.RENTED)
    }

    fun isAgent(listing: Listing): Boolean {
        val agentId = mandateAccess.agentIdOrNull() ?: return false
        return listing.agentId == agentId
    }

    /** The listing [id] if the world holds it, whoever may read it: `404 LISTING_NOT_FOUND` otherwise. */
    fun find(id: Long): Listing = world.listing(id) ?: throw NotFoundException(ErrorCode.LISTING_NOT_FOUND)

    /** The listing [id] as the persona may read it (`ensureCanRead`, then the exact location for its agent only). */
    fun read(id: Long): Listing {
        val listing = find(id)
        if (listing.status !in PUBLIC_STATUSES && !isAgent(listing)) {
            throw NotFoundException(ErrorCode.LISTING_NOT_FOUND)
        }
        return if (isAgent(listing)) listing else listing.copy(accessDirections = null, latitude = null, longitude = null)
    }

    /** A readable listing the persona must be the agent of: `403 HTTP_ACCESS_DENIED` otherwise. */
    fun own(listing: Listing): Listing {
        if (!isAgent(listing)) throw AccessDeniedException(ErrorCode.HTTP_ACCESS_DENIED)
        return listing
    }

    /** The photos of a readable [listing] the persona may see, oldest first: its agent's as asked, VERIFIED otherwise. */
    fun images(listing: Listing, request: SearchListingImageRequest): List<ListingImage> {
        val statuses = if (isAgent(listing)) request.statuses else listOf(ImageStatus.VERIFIED)
        return world.images(listing.id)
            .filter { statuses.isEmpty() || it.status in statuses }
            .sortedBy { it.id }
    }

    fun restrict(request: SearchListingRequest): SearchListingRequest =
        if (request.agentId != null && request.agentId == mandateAccess.agentIdOrNull()) {
            request
        } else {
            request.copy(statuses = listOf(ListingStatus.PUBLISHED))
        }
}

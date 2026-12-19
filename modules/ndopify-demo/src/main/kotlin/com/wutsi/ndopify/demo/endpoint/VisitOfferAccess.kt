package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.demo.world.DemoVisitsAndOffers
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.visit.dto.SearchVisitRequest
import com.wutsi.ndopify.visit.dto.Visit
import org.springframework.stereotype.Component

/**
 * Who may read or act on the world's visits and offers: the server's `VisitAccessService`, `VisitEndpoints` and
 * `OfferAccessService`, copied, for the signed-in persona. Each check answers `404` for an id the world doesn't hold,
 * then `403` with the server's code.
 * - a visit: its agent reads it (`403 VISIT_ACCESS_DENIED`), without its code, address or position, which the server
 *   gives to the visit's customer only: no persona is a customer;
 * - a cancel: the visit's mandate's agent ([MandateAccess.ownMandate], `403 MANDATE_ACCESS_DENIED`), as the server
 *   checks an agent's cancel through `MandateAccessService.ensureCanUpdate`;
 * - a search: the persona's own visits; any `agent-id` but its own is `403 VISIT_ACCESS_DENIED`, so that another
 *   agent's id never reveals its visits;
 * - the co-brokerage visits of a listing: its agent only (`403 VISIT_ACCESS_DENIED`);
 * - an offer, and every action on it: its search mandate's agent only (`403 MANDATE_ACCESS_DENIED`), read through the
 *   search mandate and never through `sellerAgentId`. The server lets the listing's agent read an offer only once it
 *   was received (forwarded or transmitted), never a DRAFT, so the world's draft is its search agent's alone;
 * - the home offers of an agent: that agent only (`403 MANDATE_ACCESS_DENIED`, `ensureIsHomeAgent`).
 *
 * No persona is an admin, so the server's admin bypass is not copied.
 */
@Component
class VisitOfferAccess(
    private val mandates: MandateAccess,
    private val listings: ListingAccess,
    private val world: DemoVisitsAndOffers,
) {
    /** The visit [id] as its agent reads it: `404 VISIT_NOT_FOUND`, then `403 VISIT_ACCESS_DENIED`. */
    fun readVisit(id: Long): Visit {
        val visit = findVisit(id)
        if (visit.agentId != mandates.agentId()) throw AccessDeniedException(ErrorCode.VISIT_ACCESS_DENIED)
        return visit.copy(code = null, address = null, latitude = null, longitude = null)
    }

    /** The visit [id] its mandate's agent may cancel: `404 VISIT_NOT_FOUND`, then `403 MANDATE_ACCESS_DENIED`. */
    fun ownVisit(id: Long): Visit {
        val visit = findVisit(id)
        mandates.ownMandate(visit.mandateId)
        return visit
    }

    /** [request] restricted to the persona's own visits: `403 VISIT_ACCESS_DENIED` if it asks for another agent's. */
    fun restrict(request: SearchVisitRequest): SearchVisitRequest {
        val agentId = mandates.agentId()
        if (request.agentIds.any { it != agentId }) throw AccessDeniedException(ErrorCode.VISIT_ACCESS_DENIED)
        return request.copy(agentIds = listOf(agentId))
    }

    /** The listing [listingId] if the persona is its agent: `404 LISTING_NOT_FOUND`, then `403 VISIT_ACCESS_DENIED`. */
    fun ownListing(listingId: Long) {
        val listing = listings.find(listingId)
        if (!listings.isAgent(listing)) throw AccessDeniedException(ErrorCode.VISIT_ACCESS_DENIED)
    }

    /** The offer [id] as its search agent reads it: `404 OFFER_NOT_FOUND`, then `403 MANDATE_ACCESS_DENIED`. */
    fun readOffer(id: Long): Offer = ownOffer(id)

    /** The offer [id] its search agent may edit, send or delete: `404 OFFER_NOT_FOUND`, then `403 MANDATE_ACCESS_DENIED`. */
    fun ownOffer(id: Long): Offer {
        val offer = world.offer(id) ?: throw NotFoundException(ErrorCode.OFFER_NOT_FOUND)
        mandates.ownMandate(offer.mandateId)
        return offer
    }

    /** The home of [agentId] if it is the persona's: `403 MANDATE_ACCESS_DENIED` otherwise. */
    fun ownHome(agentId: Long) {
        if (agentId != mandates.agentId()) throw AccessDeniedException(ErrorCode.MANDATE_ACCESS_DENIED)
    }

    private fun findVisit(id: Long): Visit = world.visit(id) ?: throw NotFoundException(ErrorCode.VISIT_NOT_FOUND)
}

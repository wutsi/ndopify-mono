package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.offer.dto.Offer
import com.wutsi.ndopify.offer.dto.OfferSignatureRole
import com.wutsi.ndopify.offer.dto.OfferStatus
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.sandbox.world.SandboxMandates
import com.wutsi.ndopify.sandbox.world.SandboxVisitsAndOffers
import com.wutsi.ndopify.visit.dto.SearchVisitRequest
import com.wutsi.ndopify.visit.dto.Visit
import org.springframework.stereotype.Component
import java.time.Clock

/**
 * Who may read or act on the world's visits and offers: the server's `VisitAccessService`, `VisitEndpoints` and
 * `OfferAccessService`, copied, for the signed-in persona. Each check answers `404` for an id the world doesn't hold,
 * then `403` with the server's code.
 * - a visit: its agent reads it (`403 VISIT_ACCESS_DENIED`), without its code, address or position, which the server
 *   gives to the visit's customer only: no persona is a customer;
 * - a confirmation or a cancel: the visit's mandate's agent ([MandateAccess.ownMandate], `403 MANDATE_ACCESS_DENIED`),
 *   as the server checks an agent's through `MandateAccessService.ensureCanUpdate`;
 * - a search: the persona's own visits; any `agent-id` but its own is `403 VISIT_ACCESS_DENIED`, so that another
 *   agent's id never reveals its visits;
 * - the co-brokerage visits of a listing: its agent only (`403 VISIT_ACCESS_DENIED`);
 * - an offer: its search mandate's agent at every status, or the listing mandate's agent once the offer was received
 *   (`OfferStatuses.RECEIVED`), read through the mandates and never through `sellerAgentId` (`403 MANDATE_ACCESS_DENIED`); its every
 *   action stays its search mandate's agent's alone. The listing's agent never reads a DRAFT, so the world's draft is its
 *   search agent's alone;
 * - the home offers of an agent: that agent only (`403 MANDATE_ACCESS_DENIED`, `ensureIsHomeAgent`);
 * - an offer's e-signature link, its read and its answers: its buyer only, from an `e-signature` token whose party is
 *   the search mandate's customer's (`OfferAccessService.ensureIsBuyer`, `403 OFFER_ACCESS_DENIED`); an unknown link and
 *   a DRAFT are `404 OFFER_NOT_FOUND`. No owner is a persona, so the server's owner branch is not copied. The link read
 *   carries none of the other side: no seller name, no agent ids and no document ids, which the server maps for the
 *   agent-side read only, and only the buyer's own signatures.
 *
 * No persona is an admin, so the server's admin bypass is not copied.
 */
@Component
class VisitOfferAccess(
    private val current: CurrentPersona,
    private val customers: SandboxMandates,
    private val mandates: MandateAccess,
    private val listings: ListingAccess,
    private val world: SandboxVisitsAndOffers,
    private val clock: Clock,
) {
    /** The visit [id] as its agent reads it: `404 VISIT_NOT_FOUND`, then `403 VISIT_ACCESS_DENIED`. */
    fun readVisit(id: Long): Visit {
        val visit = findVisit(id)
        if (visit.agentId != mandates.agentId()) throw AccessDeniedException(ErrorCode.VISIT_ACCESS_DENIED)
        return visit.copy(code = null, address = null, latitude = null, longitude = null)
    }

    /** The visit [id] its mandate's agent may confirm or cancel: `404 VISIT_NOT_FOUND`, then `403 MANDATE_ACCESS_DENIED`. */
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

    private val received = setOf(
        OfferStatus.WITH_AGENT,
        OfferStatus.WITH_OWNER,
        OfferStatus.OWNER_APPROVED,
        OfferStatus.OWNER_REFUSED,
        OfferStatus.CLOSED_BY_ACCEPTANCE,
    )

    /**
     * The offer [id] as the persona reads it — the server's `OfferService.find`: the search mandate's agent at every
     * status, or the listing mandate's agent once the offer was received (`OfferStatuses.RECEIVED`); 404
     * OFFER_NOT_FOUND, then 403 MANDATE_ACCESS_DENIED.
     */
    fun readOffer(id: Long): Offer {
        val offer = world.offer(id) ?: throw NotFoundException(ErrorCode.OFFER_NOT_FOUND)
        val searchAgent = customers.mandates.firstOrNull { it.id == offer.mandateId }?.agentId
        val listingAgent = customers.mandates.firstOrNull { it.id == listings.find(offer.listingId).mandateId }?.agentId
        val agentId = mandates.agentId()
        val allowed = agentId == searchAgent || (agentId == listingAgent && offer.status in received)
        if (!allowed) throw AccessDeniedException(ErrorCode.MANDATE_ACCESS_DENIED)
        return offer
    }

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

    /** The offer behind [linkId] as its buyer reads it: `404 OFFER_NOT_FOUND`, then `403 OFFER_ACCESS_DENIED`. */
    fun readLink(linkId: String): Offer {
        val offer = findLink(linkId)
        ensureIsBuyer(offer)
        return offer.copy(
            sellerName = "",
            sellerAgentId = -1,
            buyerAgentId = -1,
            documentIds = emptyList(),
            signatures = offer.signatures.filter { it.role == OfferSignatureRole.BUYER },
            contentHash = world.contentHash(offer),
            callerRole = OfferSignatureRole.BUYER,
        )
    }

    /**
     * The offer behind [linkId] its buyer may sign or refuse, in `OfferAnswerService`'s order: `400
     * HTTP_INVALID_PARAMETER` (an empty hash), `404 OFFER_NOT_FOUND`, `403 OFFER_ACCESS_DENIED`, `409
     * OFFER_NOT_AWAITING_BUYER`, `409 OFFER_EXPIRED` (past its deadline), then `409 OFFER_CONTENT_MISMATCH` when
     * [contentHash] (trimmed, case-insensitive) is not the offer's.
     */
    fun answerLink(linkId: String, contentHash: String): Offer {
        if (contentHash.isBlank()) throw BadRequestException(ErrorCode.HTTP_INVALID_PARAMETER)
        val offer = findLink(linkId)
        ensureIsBuyer(offer)
        if (offer.status != OfferStatus.AWAITING_BUYER) throw ConflictException(ErrorCode.OFFER_NOT_AWAITING_BUYER)
        if (offer.deadline?.toInstant()?.isBefore(clock.instant()) == true) {
            throw ConflictException(ErrorCode.OFFER_EXPIRED)
        }
        if (!world.contentHash(offer).equals(contentHash.trim(), ignoreCase = true)) {
            throw ConflictException(ErrorCode.OFFER_CONTENT_MISMATCH)
        }
        return offer
    }

    private fun findLink(linkId: String): Offer =
        world.byLink(linkId)?.takeIf { it.status != OfferStatus.DRAFT } ?: throw NotFoundException(ErrorCode.OFFER_NOT_FOUND)

    private fun ensureIsBuyer(offer: Offer) {
        val principal = current.principal()
        if (principal.application != ApplicationCode.E_SIGNATURE) throw AccessDeniedException(ErrorCode.OFFER_ACCESS_DENIED)

        val mandate = customers.mandates.firstOrNull { it.id == offer.mandateId }
        val customer = customers.customers.firstOrNull { it.id == mandate?.customerId }
        if (customer == null || customer.party.id != principal.partyId) {
            throw AccessDeniedException(ErrorCode.OFFER_ACCESS_DENIED)
        }
    }

    private fun findVisit(id: Long): Visit = world.visit(id) ?: throw NotFoundException(ErrorCode.VISIT_NOT_FOUND)
}

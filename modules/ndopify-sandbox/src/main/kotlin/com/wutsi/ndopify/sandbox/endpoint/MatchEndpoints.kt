package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.match.dto.GetMatchResponse
import com.wutsi.ndopify.match.dto.Match
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.match.dto.SearchMatchRequest
import com.wutsi.ndopify.match.dto.SearchMatchResponse
import com.wutsi.ndopify.sandbox.world.SandboxListings
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * The matches of Partner Central's mandate and listing pages (`NdMatchClient`), as the server's `MatchEndpoints`
 * checks them: a search needs a `mandate-id` or a `listing-id` (`400 HTTP_MISSING_PARAMETER`); each mandate must be
 * readable ([MandateAccess.readMandate]: `404`, then `403 MANDATE_ACCESS_DENIED`), each listing readable and the
 * persona's own ([ListingAccess]: `404 LISTING_NOT_FOUND`, then `403 HTTP_ACCESS_DENIED`). No `status` means ACTIVE.
 * A `mandate-id`-only search is live-only (an APPROVED or UNDER_OFFER search, a PUBLISHED listing); a `listing-id`
 * search is the listing's whole proposal history. The order is the server's: own listings first, then best score.
 *
 * The actions Partner Central offers (propose, resend, dismiss) are the search agent's only
 * ([MandateAccess.ownMandate]) and answer an empty `200` that changes nothing: the server's `409`s are not copied, since
 * the world never moves and the card always offers the action its state allows. The others (shortlist, the bulk
 * propose, accept, reject, visits) answer `501`.
 */
@RestController
@RequestMapping("/v1/matches")
class MatchEndpoints(
    private val mandateAccess: MandateAccess,
    private val listingAccess: ListingAccess,
    private val world: SandboxListings,
) {
    companion object {
        private val LIVE_SEARCHES = setOf(MandateStatus.APPROVED, MandateStatus.UNDER_OFFER)
    }

    @GetMapping
    fun search(@ModelAttribute request: SearchMatchRequest): SearchMatchResponse {
        if (request.mandateIds.isEmpty() && request.listingIds.isEmpty()) {
            throw BadRequestException(ErrorCode.HTTP_MISSING_PARAMETER)
        }
        val mandates = request.mandateIds.distinct().map { mandateAccess.readMandate(it) }
        request.listingIds.distinct().forEach { listingAccess.own(listingAccess.read(it)) }

        val statuses = request.statuses.ifEmpty { listOf(MatchStatus.ACTIVE) }
        val liveOnly = request.listingIds.isEmpty()
        val matches = world.matches
            .filter { request.mandateIds.isEmpty() || it.mandateId in request.mandateIds }
            .filter { request.listingIds.isEmpty() || it.listingId in request.listingIds }
            .filter { it.status in statuses }
            .filter { !liveOnly || live(it, mandates.first { mandate -> mandate.id == it.mandateId }.status) }
            .sortedWith(compareBy<Match> { it.coBrokerage }.thenByDescending { it.score }.thenBy { it.id })
            .drop(request.offset)
            .take(request.limit)
        return SearchMatchResponse(matches = matches)
    }

    @GetMapping("/{id:\\d+}")
    fun get(@PathVariable id: Long): GetMatchResponse {
        val match = find(id)
        mandateAccess.readMandate(match.mandateId)
        return GetMatchResponse(match = match)
    }

    @PostMapping("/{id}/propose")
    fun propose(@PathVariable id: Long) {
        mandateAccess.ownMandate(find(id).mandateId)
    }

    @PostMapping("/{id}/resend")
    fun resend(@PathVariable id: Long) {
        mandateAccess.ownMandate(find(id).mandateId)
    }

    @PostMapping("/{id}/dismiss")
    fun dismiss(@PathVariable id: Long) {
        mandateAccess.ownMandate(find(id).mandateId)
    }

    private fun find(id: Long): Match = world.match(id) ?: throw NotFoundException(ErrorCode.MATCH_NOT_FOUND)

    private fun live(match: Match, mandateStatus: MandateStatus): Boolean =
        mandateStatus in LIVE_SEARCHES && world.listing(match.listingId)?.status == ListingStatus.PUBLISHED
}

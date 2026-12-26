package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.sandbox.world.SandboxVisitsAndOffers
import com.wutsi.ndopify.visit.dto.CancelVisitRequest
import com.wutsi.ndopify.visit.dto.GetVisitResponse
import com.wutsi.ndopify.visit.dto.ScheduleVisitRequest
import com.wutsi.ndopify.visit.dto.SearchCoBrokerageVisitResponse
import com.wutsi.ndopify.visit.dto.SearchVisitRequest
import com.wutsi.ndopify.visit.dto.SearchVisitResponse
import com.wutsi.ndopify.visit.dto.Visit
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/**
 * The visits of Partner Central's Espace agent, mandate page and visit page (`NdVisitClient`), as the server's
 * `VisitEndpoints` checks them ([VisitOfferAccess]).
 *
 * The search is the persona's own, then filtered on what Partner Central sends: `mandate-id`, `match-id`,
 * `listing-id`, `status`, `offset` and `limit`, newest first. `ended-from` is accepted and not applied: it only narrows
 * the EXPIRED and COMPLETED visits (as the DTO says), and the world holds none. The co-brokerage visits, those other
 * agents organize on the persona's listings, are none in the world: an empty list, after the server's checks of a
 * `listing-id` (`400 HTTP_INVALID_PARAMETER` for a blank or non-positive one, then `404 LISTING_NOT_FOUND`, then
 * `403 VISIT_ACCESS_DENIED`).
 *
 * The confirmation and the cancel Partner Central offers are the mandate's agent's only and answer an empty `200` that
 * changes nothing: neither the server's `400 VISIT_INVALID_SLOT` nor its `409`s are copied, since the world never moves.
 * Every other visit action answers `501`.
 */
@RestController
@RequestMapping("/v1/visits")
class VisitEndpoints(
    private val access: VisitOfferAccess,
    private val world: SandboxVisitsAndOffers,
) {
    @GetMapping
    fun search(@ModelAttribute request: SearchVisitRequest): SearchVisitResponse {
        val restricted = access.restrict(request)
        val visits = world.visits
            .filter { it.agentId in restricted.agentIds }
            .filter { restricted.mandateIds.isEmpty() || it.mandateId in restricted.mandateIds }
            .filter { restricted.matchIds.isEmpty() || it.matchId in restricted.matchIds }
            .filter { restricted.listingIds.isEmpty() || it.listingId in restricted.listingIds }
            .filter { restricted.statuses.isEmpty() || it.status in restricted.statuses }
            .sortedWith(compareByDescending<Visit> { it.createdAt }.thenByDescending { it.id })
            .drop(restricted.offset)
            .take(restricted.limit)
        return SearchVisitResponse(visits = visits.map { world.summary(it) })
    }

    @GetMapping("/{id:\\d+}")
    fun get(@PathVariable id: Long): GetVisitResponse = GetVisitResponse(visit = access.readVisit(id))

    @GetMapping("/co-brokerage")
    fun coBrokerage(@RequestParam(name = "listing-id", required = false) listingId: String?): SearchCoBrokerageVisitResponse {
        if (listingId != null) {
            // A present but blank or non-positive id is a bad request: it never widens to the agent-wide list
            val id = listingId.trim().toLongOrNull()
            if (id == null || id <= 0) throw BadRequestException(ErrorCode.HTTP_INVALID_PARAMETER)
            access.ownListing(id)
        }
        return SearchCoBrokerageVisitResponse()
    }

    @PostMapping("/{id}/schedule")
    fun schedule(@PathVariable id: Long, @RequestBody request: ScheduleVisitRequest) {
        access.ownVisit(id)
    }

    @PostMapping("/{id}/cancel")
    fun cancel(@PathVariable id: Long, @RequestBody request: CancelVisitRequest) {
        access.ownVisit(id)
    }
}

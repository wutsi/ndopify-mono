package com.wutsi.ndopify.npc.client.ndopify

import com.wutsi.ndopify.visit.dto.CancelVisitRequest
import com.wutsi.ndopify.visit.dto.CheckInVisitRequest
import com.wutsi.ndopify.visit.dto.CheckOutVisitRequest
import com.wutsi.ndopify.visit.dto.CoBrokerageVisitSummary
import com.wutsi.ndopify.visit.dto.CreateMatchVisitRequest
import com.wutsi.ndopify.visit.dto.GetVisitResponse
import com.wutsi.ndopify.visit.dto.NoShowVisitRequest
import com.wutsi.ndopify.visit.dto.ScheduleVisitRequest
import com.wutsi.ndopify.visit.dto.SearchCoBrokerageVisitResponse
import com.wutsi.ndopify.visit.dto.SearchVisitResponse
import com.wutsi.ndopify.visit.dto.Visit
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.dto.VisitSummary
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient
import org.springframework.web.client.body
import java.time.Instant

/**
 * Client for ndopify-server's agent-side visit endpoints (`/v1/visits`). ndopify-server answers 403 for another
 * agent's visit, 404 when it is gone, and 409 when its status no longer allows the action. The customer's code is
 * never returned to the agent. Visits are tenant-scoped by `X-Tenant-ID` (the shared interceptor, see
 * `RestConfiguration`).
 */
@Service
class NdVisitClient(
    @Value("\${ndopify.server.api.base-url}") baseUrl: String,

    builder: RestClient.Builder,
) {
    private val rest: RestClient = builder
        .baseUrl(baseUrl)
        .build()

    fun get(id: Long): Visit =
        rest.get()
            .uri("/v1/visits/{id}", id)
            .retrieve()
            .body<GetVisitResponse>()
            ?.visit
            ?: Visit()

    /**
     * The visits of [agentId] in [statuses], one `status` parameter each; every one of the mandate [mandateId] when
     * given. With [endedFrom] given, only the visits that ended at or after it are asked for (ndopify-server filters
     * `EXPIRED` and `COMPLETED` only); without it the query carries no `ended-from` parameter.
     */
    fun search(
        agentId: Long,
        statuses: List<VisitStatus>,
        limit: Int = 20,
        mandateId: Long? = null,
        endedFrom: Instant? = null,
    ): List<VisitSummary> = find(agentId, statuses, limit, mandateId, emptyList(), emptyList(), endedFrom)

    /** The visits of [agentId] in [statuses] on the matches [matchIds], one `match-id` parameter each. */
    fun searchByMatches(
        agentId: Long,
        statuses: List<VisitStatus>,
        matchIds: List<Long>,
        limit: Int = 20,
    ): List<VisitSummary> = find(agentId, statuses, limit, null, matchIds, emptyList())

    /** The visits of [agentId] in [statuses] of the listings [listingIds], one `listing-id` parameter each. */
    fun searchByListings(
        agentId: Long,
        statuses: List<VisitStatus>,
        listingIds: List<Long>,
        limit: Int = 100,
    ): List<VisitSummary> = find(agentId, statuses, limit, null, emptyList(), listingIds)

    private fun find(
        agentId: Long,
        statuses: List<VisitStatus>,
        limit: Int,
        mandateId: Long?,
        matchIds: List<Long>,
        listingIds: List<Long>,
        endedFrom: Instant? = null,
    ): List<VisitSummary> =
        rest.get()
            .uri { uri ->
                uri.path("/v1/visits")
                    .queryParam("agent-id", agentId)
                mandateId?.let { uri.queryParam("mandate-id", it) }
                matchIds.forEach { uri.queryParam("match-id", it) }
                listingIds.forEach { uri.queryParam("listing-id", it) }
                statuses.forEach { uri.queryParam("status", it) }
                endedFrom?.let { uri.queryParam("ended-from", it) }
                uri.queryParam("limit", limit).build()
            }
            .retrieve()
            .body<SearchVisitResponse>()
            ?.visits
            ?: emptyList()

    /** The visits another agent organizes on [listingId]; the listing agent's block. */
    fun coBrokerageOnListing(listingId: Long): List<CoBrokerageVisitSummary> =
        rest.get()
            .uri { uri -> uri.path("/v1/visits/co-brokerage").queryParam("listing-id", listingId).build() }
            .retrieve()
            .body<SearchCoBrokerageVisitResponse>()
            ?.visits
            ?: emptyList()

    /** The caller's co-brokerage visits across all its listings; the home page's block. */
    fun coBrokerage(): List<CoBrokerageVisitSummary> =
        rest.get()
            .uri("/v1/visits/co-brokerage")
            .retrieve()
            .body<SearchCoBrokerageVisitResponse>()
            ?.visits
            ?: emptyList()

    /** Confirms a REQUESTED visit at [request]'s slot and type. */
    fun schedule(id: Long, request: ScheduleVisitRequest) {
        rest.post().uri("/v1/visits/{id}/schedule", id).body(request).retrieve().toBodilessEntity()
    }

    /** Books a visit for an accepted match; the agent picks the type and the slot. */
    fun createForMatch(matchId: Long, request: CreateMatchVisitRequest) {
        rest.post().uri("/v1/matches/{id}/visits", matchId).body(request).retrieve().toBodilessEntity()
    }

    /** Cancels a REQUESTED or CONFIRMED visit. */
    fun cancel(id: Long, request: CancelVisitRequest) {
        rest.post().uri("/v1/visits/{id}/cancel", id).body(request).retrieve().toBodilessEntity()
    }

    /** Starts a CONFIRMED visit with the customer's code, in its check-in window. */
    fun checkIn(id: Long, request: CheckInVisitRequest) {
        rest.post().uri("/v1/visits/{id}/check-in", id).body(request).retrieve().toBodilessEntity()
    }

    /** Records the customer's absence on a CONFIRMED visit, from 15 min after its slot. */
    fun noShow(id: Long, request: NoShowVisitRequest) {
        rest.post().uri("/v1/visits/{id}/no-show", id).body(request).retrieve().toBodilessEntity()
    }

    /** Ends a CHECKED_IN visit with the agent's private report, at least 10 min after its check-in. */
    fun checkOut(id: Long, request: CheckOutVisitRequest) {
        rest.post().uri("/v1/visits/{id}/check-out", id).body(request).retrieve().toBodilessEntity()
    }
}

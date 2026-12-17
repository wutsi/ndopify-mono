package com.wutsi.ndopify.npc.client.ndopify

import com.wutsi.ndopify.mandate.dto.CancelMandateRequest
import com.wutsi.ndopify.mandate.dto.CoBrokerage
import com.wutsi.ndopify.mandate.dto.ConfirmMandateRequest
import com.wutsi.ndopify.mandate.dto.CreateMandateRequest
import com.wutsi.ndopify.mandate.dto.CreateMandateResponse
import com.wutsi.ndopify.mandate.dto.GetMandateCoBrokerageResponse
import com.wutsi.ndopify.mandate.dto.GetMandateConfirmationResponse
import com.wutsi.ndopify.mandate.dto.GetMandateResponse
import com.wutsi.ndopify.mandate.dto.GetOwnershipVerificationResponse
import com.wutsi.ndopify.mandate.dto.Mandate
import com.wutsi.ndopify.mandate.dto.MandateConfirmation
import com.wutsi.ndopify.mandate.dto.MandateStats
import com.wutsi.ndopify.mandate.dto.MandateSummary
import com.wutsi.ndopify.mandate.dto.OwnershipVerification
import com.wutsi.ndopify.mandate.dto.RequestMandateApprovalRequest
import com.wutsi.ndopify.mandate.dto.SearchMandateResponse
import com.wutsi.ndopify.mandate.dto.SearchMandateStatsResponse
import com.wutsi.ndopify.mandate.dto.UpdateMandateCoBrokerageRequest
import com.wutsi.ndopify.mandate.dto.UpdateMandateRequest
import com.wutsi.ndopify.npc.ui.mandate.MandateRules
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient
import org.springframework.web.client.body
import java.time.Instant

/**
 * Client for the ndopify-server mandate endpoints (`/v1/mandates`).
 * Mandates are tenant-scoped: the `X-Tenant-ID` header (see `RestConfiguration`) decides which tenant receives it.
 */
@Service
class NdMandateClient(
    @Value("\${ndopify.server.api.base-url}") baseUrl: String,

    builder: RestClient.Builder,
) {
    companion object {
        /** ndopify-server's maximum page size: the home page folds what it doesn't show, so load as many as allowed. */
        const val ACTIVE_LIMIT = 100

        /** The most ended mandates the home reads: ndopify-server's maximum page size. */
        const val ENDED_LIMIT = 100
    }

    private val rest: RestClient = builder
        .baseUrl(baseUrl)
        .build()

    /** Records a mandate: the server finds or creates the customer from its contact details. */
    fun create(request: CreateMandateRequest): CreateMandateResponse =
        rest.post()
            .uri("/v1/mandates")
            .body(request)
            .retrieve()
            .body<CreateMandateResponse>()
            ?: CreateMandateResponse()

    /** What a confirmation link resolves to, without consuming it; the DTO's default (UNKNOWN) when unavailable. */
    fun confirmation(token: String): MandateConfirmation =
        rest.get()
            .uri { uri -> uri.path("/v1/mandates/confirmation").queryParam("token", token).build() }
            .retrieve()
            .body<GetMandateConfirmationResponse>()
            ?.confirmation
            ?: MandateConfirmation()

    /** Consumes the link: confirms the address and dispatches the mandate, or throws the server's 404/409. */
    fun confirm(token: String) {
        rest.post()
            .uri("/v1/mandates/confirmation")
            .body(ConfirmMandateRequest(token))
            .retrieve()
            .toBodilessEntity()
    }

    fun get(id: Long): Mandate =
        rest.get()
            .uri("/v1/mandates/{id}", id)
            .retrieve()
            .body<GetMandateResponse>()
            ?.mandate
            ?: Mandate()

    /**
     * The ownership verdict of a LISTING mandate (#297): a status and its reason codes, read on every page view and
     * never cached. A missing body is the DTO's default (`UNKNOWN`), which the page reads as unavailable.
     */
    fun ownership(id: Long): OwnershipVerification =
        rest.get()
            .uri("/v1/mandates/{id}/ownership", id)
            .retrieve()
            .body<GetOwnershipVerificationResponse>()
            ?.verification
            ?: OwnershipVerification()

    /**
     * The agent's mandates in progress ([MandateRules.ACTIVE]: assigned, waiting for the customer's signature, signed,
     * or parked under offer), one `status` parameter each.
     */
    fun active(agentId: Long): List<MandateSummary> =
        rest.get()
            .uri { uri ->
                uri.path("/v1/mandates").queryParam("agent-id", agentId)
                MandateRules.ACTIVE.forEach { uri.queryParam("status", it) }
                uri.queryParam("limit", ACTIVE_LIMIT).build()
            }
            .retrieve()
            .body<SearchMandateResponse>()
            ?.mandates
            ?: emptyList()

    /** The agent's mandates that ended ([MandateRules.ENDED]) at or after [closedFrom], at most [ENDED_LIMIT]. */
    fun ended(agentId: Long, closedFrom: Instant): List<MandateSummary> =
        rest.get()
            .uri { uri ->
                uri.path("/v1/mandates").queryParam("agent-id", agentId)
                MandateRules.ENDED.forEach { uri.queryParam("status", it) }
                uri.queryParam("closed-from", closedFrom)
                uri.queryParam("limit", ENDED_LIMIT).build()
            }
            .retrieve()
            .body<SearchMandateResponse>()
            ?.mandates
            ?: emptyList()

    /**
     * The mandates among [ids] that are [agentId]'s, in one call (none without [ids]): ndopify-server leaves out any
     * other agent's, so a mandate that isn't returned isn't the agent's.
     */
    fun searchByIds(ids: List<Long>, agentId: Long): List<MandateSummary> {
        if (ids.isEmpty()) {
            return emptyList()
        }
        return rest.get()
            .uri { uri ->
                ids.forEach { uri.queryParam("id", it) }
                uri.path("/v1/mandates")
                    .queryParam("agent-id", agentId)
                    .queryParam("limit", ids.size)
                    .build()
            }
            .retrieve()
            .body<SearchMandateResponse>()
            ?.mandates
            ?: emptyList()
    }

    /** The mandates offered to the agent (a PENDING offer), in one call. */
    fun offered(agentId: Long): List<MandateSummary> =
        rest.get()
            .uri("/v1/mandates?offered-to={agentId}", agentId)
            .retrieve()
            .body<SearchMandateResponse>()
            ?.mandates
            ?: emptyList()

    /** How each of [mandateIds] is doing: its matching pool, interested clients and visits. One call; none without an id. */
    fun stats(mandateIds: List<Long>): Map<Long, MandateStats> {
        if (mandateIds.isEmpty()) return emptyMap()
        return rest.get()
            .uri { uri ->
                mandateIds.forEach { uri.queryParam("mandate-id", it) }
                uri.path("/v1/mandates/stats").build()
            }
            .retrieve()
            .body<SearchMandateStatsResponse>()
            ?.stats
            ?.associateBy { it.mandateId }
            ?: emptyMap()
    }

    fun update(id: Long, request: UpdateMandateRequest) {
        rest.post().uri("/v1/mandates/{id}", id).body(request).retrieve().toBodilessEntity()
    }

    /** Sends the mandate to the customer for signature (again, for a mandate already waiting for it), with its terms. */
    fun requestApproval(id: Long, request: RequestMandateApprovalRequest = RequestMandateApprovalRequest()) {
        rest.post().uri("/v1/mandates/{id}/request-approval", id).body(request).retrieve().toBodilessEntity()
    }

    /**
     * The mandate's co-brokerage offer (its share and the estimate on its own figures); a missing body is the DTO's
     * default, which the page reads as the default share.
     */
    fun coBrokerage(id: Long): CoBrokerage =
        rest.get()
            .uri("/v1/mandates/{id}/co-brokerage", id)
            .retrieve()
            .body<GetMandateCoBrokerageResponse>()
            ?.coBrokerage
            ?: CoBrokerage()

    /** Sets the mandate's co-brokerage share, its own action: its contract, if any, is untouched. */
    fun updateCoBrokerage(id: Long, request: UpdateMandateCoBrokerageRequest): CoBrokerage =
        rest.post()
            .uri("/v1/mandates/{id}/co-brokerage", id)
            .body(request)
            .retrieve()
            .body<GetMandateCoBrokerageResponse>()
            ?.coBrokerage
            ?: CoBrokerage()

    fun cancel(id: Long, request: CancelMandateRequest) {
        rest.post().uri("/v1/mandates/{id}/cancel", id).body(request).retrieve().toBodilessEntity()
    }
}

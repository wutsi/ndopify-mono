package com.wutsi.ndopify.npc.client.ndopify

import com.wutsi.ndopify.mandate.dto.Assignment
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.mandate.dto.AssignmentSummary
import com.wutsi.ndopify.mandate.dto.GetAssignmentResponse
import com.wutsi.ndopify.mandate.dto.SearchAssignmentResponse
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient
import org.springframework.web.client.body

/**
 * Client for the ndopify-server assignment endpoints (`/v1/assignments`): the assignments of a mandate to an agent.
 * Accept and decline are only for the assignment's agent: ndopify-server checks it from the `Authorization` token.
 */
@Service
class NdAssignmentClient(
    @Value("\${ndopify.server.api.base-url}") baseUrl: String,

    builder: RestClient.Builder,
) {
    private val rest: RestClient = builder
        .baseUrl(baseUrl)
        .build()

    /** The agent's open assignments, newest first. */
    fun pending(agentId: Long): List<AssignmentSummary> =
        rest.get()
            .uri("/v1/assignments?agent-id={agentId}&status={status}", agentId, AssignmentStatus.PENDING)
            .retrieve()
            .body<SearchAssignmentResponse>()
            ?.assignments
            ?: emptyList()

    /**
     * The assignment, for its mandate id. Like accept and decline, ndopify-server answers it only to the assignment's agent (or an
     * admin): a stranger's is a 403, a gone one a 404.
     */
    fun get(id: Long): Assignment =
        rest.get()
            .uri("/v1/assignments/{id}", id)
            .retrieve()
            .body<GetAssignmentResponse>()
            ?.assignment
            ?: Assignment()

    fun accept(id: Long) {
        rest.post().uri("/v1/assignments/{id}/accept", id).retrieve().toBodilessEntity()
    }

    fun decline(id: Long) {
        rest.post().uri("/v1/assignments/{id}/decline", id).retrieve().toBodilessEntity()
    }

    /** The mandate's accepted assignment, if it was assigned through one. */
    fun accepted(mandateId: Long): AssignmentSummary? =
        rest.get()
            .uri("/v1/assignments?mandate-id={mandateId}&status={status}", mandateId, AssignmentStatus.ACCEPTED)
            .retrieve()
            .body<SearchAssignmentResponse>()
            ?.assignments
            ?.firstOrNull()
}

package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.mandate.dto.GetAssignmentResponse
import com.wutsi.ndopify.mandate.dto.SearchAssignmentRequest
import com.wutsi.ndopify.mandate.dto.SearchAssignmentResponse
import com.wutsi.ndopify.sandbox.world.SandboxMandates
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * The assignments of a mandate to an agent (`/v1/assignments`) that Partner Central's home and mandate page read: the
 * signed-in persona's only ([MandateAccess]).
 *
 * The search starts from the persona's own assignments, whatever `agent-id` asks: the server forces it to the
 * caller's agent, so another agent's id can never widen it here. Accept and decline answer the server's success and
 * change nothing: the assignment stays pending, and a restart brings back the same world.
 */
@RestController
@RequestMapping("/v1/assignments")
class AssignmentEndpoints(
    private val access: MandateAccess,
    private val world: SandboxMandates,
) {
    @GetMapping
    fun search(@ModelAttribute request: SearchAssignmentRequest): SearchAssignmentResponse {
        val agentId = access.agentId()
        val assignments = world.assignments
            .filter { it.agentId == agentId }
            .filter { request.ids.isEmpty() || it.id in request.ids }
            .filter { request.mandateIds.isEmpty() || it.mandateId in request.mandateIds }
            .filter { request.statuses.isEmpty() || it.status in request.statuses }
            .sortedByDescending { it.createdAt }
            .drop(request.offset)
            .take(request.limit)
        return SearchAssignmentResponse(assignments = assignments.map { world.summary(it) })
    }

    @GetMapping("/{id}")
    fun get(@PathVariable id: Long): GetAssignmentResponse = GetAssignmentResponse(access.readAssignment(id))

    @PostMapping("/{id}/accept")
    fun accept(@PathVariable id: Long) {
        access.readAssignment(id)
    }

    @PostMapping("/{id}/decline")
    fun decline(@PathVariable id: Long) {
        access.readAssignment(id)
    }
}

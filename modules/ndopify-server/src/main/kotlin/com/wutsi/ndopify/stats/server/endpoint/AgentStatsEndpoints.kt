package com.wutsi.ndopify.stats.server.endpoint

import com.wutsi.ndopify.agent.dto.AgentStatsPeriod
import com.wutsi.ndopify.agent.dto.GetAgentStatsResponse
import com.wutsi.ndopify.agent.server.service.AgentAccessService
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.Parameter
import com.wutsi.ndopify.error.dto.ParameterType
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.stats.server.service.AgentStatsService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/**
 * The agent-stats read model ([AgentStatsService]), reusable by the agent profile (#709).
 *
 * `GET /v1/agents/{id}/stats` is the read; `GET /v1/agents/{id}/performance` is its deprecated alias, sharing
 * [response] so validation, lookup, payload and error order stay identical until both apps run the renamed path.
 * Any authenticated caller of the tenant may read an agent's aggregate stats (PRD-003 §7 peer view): the agent is
 * resolved by [AgentService] under Hibernate's tenant filter. Errors, in order: 401 [ErrorCode.AUTH_UNAUTHORIZED]
 * without a token, 400 [ErrorCode.HTTP_INVALID_PARAMETER] for an invalid or `UNKNOWN` `period`, 404
 * [ErrorCode.AGENT_NOT_FOUND] for an unknown or another tenant's agent.
 *
 * The stats answer the agent's recorded Earned commissions total to the agent itself (or an admin) only — `null` on
 * every row for another caller (the peer-view read).
 */
@RestController
@RequestMapping("/v1/agents")
class AgentStatsEndpoints(
    private val agentService: AgentService,
    private val service: AgentStatsService,
    private val access: AgentAccessService,
) {
    @GetMapping("/{id}/stats")
    fun stats(
        @PathVariable id: Long,
        @RequestParam(required = false) period: AgentStatsPeriod?,
    ): GetAgentStatsResponse = response(id, period)

    /** Deprecated alias of [stats]: kept until both apps run the renamed path, removed by a later cleanup story. */
    @Deprecated("Use GET /v1/agents/{id}/stats; kept until both apps run the renamed path")
    @GetMapping("/{id}/performance")
    fun legacyStats(
        @PathVariable id: Long,
        @RequestParam(required = false) period: AgentStatsPeriod?,
    ): GetAgentStatsResponse = response(id, period)

    private fun response(id: Long, period: AgentStatsPeriod?): GetAgentStatsResponse {
        val requested = period ?: AgentStatsPeriod.LAST_12_MONTHS
        if (requested == AgentStatsPeriod.UNKNOWN) {
            throw BadRequestException(
                error = Error(
                    code = ErrorCode.HTTP_INVALID_PARAMETER,
                    parameter = Parameter(name = "period", type = ParameterType.PARAMETER_TYPE_QUERY),
                ),
            )
        }
        val agent = agentService.findById(id)
        val performances = service.get(id, requested).let { rows ->
            if (access.canSeeEarnings(agent)) rows else rows.map { it.copy(earnedCommissions = null) }
        }
        return GetAgentStatsResponse(
            period = requested,
            performances = performances,
        )
    }
}

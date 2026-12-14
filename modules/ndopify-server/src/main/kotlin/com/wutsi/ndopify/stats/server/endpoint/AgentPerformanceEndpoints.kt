package com.wutsi.ndopify.stats.server.endpoint

import com.wutsi.ndopify.agent.dto.AgentPerformancePeriod
import com.wutsi.ndopify.agent.dto.GetAgentPerformanceResponse
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.Parameter
import com.wutsi.ndopify.error.dto.ParameterType
import com.wutsi.ndopify.error.server.exception.BadRequestException
import com.wutsi.ndopify.stats.server.service.AgentPerformanceService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/**
 * The agent-performance read model ([AgentPerformanceService]), reusable by the agent profile (#709).
 *
 * Any authenticated caller of the tenant may read an agent's aggregate performance (PRD-003 §7 peer view): the agent
 * is resolved by [AgentService] under Hibernate's tenant filter. Errors, in order: 401 [ErrorCode.AUTH_UNAUTHORIZED]
 * without a token, 400 [ErrorCode.HTTP_INVALID_PARAMETER] for an invalid or `UNKNOWN` `period`, 404
 * [ErrorCode.AGENT_NOT_FOUND] for an unknown or another tenant's agent.
 */
@RestController
@RequestMapping("/v1/agents")
class AgentPerformanceEndpoints(
    private val agentService: AgentService,
    private val service: AgentPerformanceService,
) {
    @GetMapping("/{id}/performance")
    fun get(
        @PathVariable id: Long,
        @RequestParam(required = false) period: AgentPerformancePeriod?,
    ): GetAgentPerformanceResponse {
        val requested = period ?: AgentPerformancePeriod.LAST_12_MONTHS
        if (requested == AgentPerformancePeriod.UNKNOWN) {
            throw BadRequestException(
                error = Error(
                    code = ErrorCode.HTTP_INVALID_PARAMETER,
                    parameter = Parameter(name = "period", type = ParameterType.PARAMETER_TYPE_QUERY),
                ),
            )
        }
        agentService.findById(id)
        return GetAgentPerformanceResponse(
            period = requested,
            performances = service.get(id, requested),
        )
    }
}

package com.wutsi.ndopify.sandbox.endpoint

import com.wutsi.ndopify.agent.dto.Agent
import com.wutsi.ndopify.agent.dto.AgentStatsPeriod
import com.wutsi.ndopify.agent.dto.CreateAgentRequest
import com.wutsi.ndopify.agent.dto.CreateAgentResponse
import com.wutsi.ndopify.agent.dto.GetAgentResponse
import com.wutsi.ndopify.agent.dto.GetAgentStatsResponse
import com.wutsi.ndopify.agent.dto.UpdateAgentRequest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.sandbox.world.SandboxAgentStats
import com.wutsi.ndopify.sandbox.world.SandboxListings
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/**
 * The agent routes Partner Central's profile, performance, Telegram and agent pages call, for the signed-in persona
 * only: another persona's id is a `404`. The one exception is the agent held as data ([SandboxListings.otherAgent]),
 * whose profile any persona reads, as the server answers any agent: his listings' cards and pages show it. A write
 * answers what the server answers on success and changes nothing.
 *
 * The creation (`POST /v1/agents`) is Partner Central's *Rejoindre Ndopify*, public on the server, so any caller: it
 * always succeeds under [CREATED_AGENT_ID] and keeps nothing; the server's refusals (an existing account, an invalid
 * Mobile Money number) are not simulated. The request holds a visitor's contact, so it is never logged.
 */
@RestController
@RequestMapping("/v1/agents")
class AgentEndpoints(
    private val current: CurrentPersona,
    private val listings: SandboxListings,
    private val agentStats: SandboxAgentStats,
) {
    companion object {
        /** The id every creation answers: no agent of the world has it, since nothing is kept. */
        const val CREATED_AGENT_ID = 1999L
    }

    @PostMapping
    fun create(@RequestBody request: CreateAgentRequest): CreateAgentResponse = CreateAgentResponse(agentId = CREATED_AGENT_ID)

    @GetMapping("/me")
    fun me(): GetAgentResponse = GetAgentResponse(agent = current.agent())

    @GetMapping("/{id}")
    fun get(@PathVariable id: Long): GetAgentResponse =
        if (id == SandboxListings.OTHER_AGENT_ID) {
            current.get()
            GetAgentResponse(agent = listings.otherAgent)
        } else {
            GetAgentResponse(agent = own(id))
        }

    /** The stats are the signed-in persona's own, built from the world. */
    @GetMapping("/{id}/stats")
    fun stats(
        @PathVariable id: Long,
        @RequestParam(required = false) period: AgentStatsPeriod?,
    ): GetAgentStatsResponse {
        val agent = own(id)
        val requested = period ?: AgentStatsPeriod.LAST_12_MONTHS
        return GetAgentStatsResponse(period = requested, performances = agentStats.of(agent.id, requested))
    }

    @PostMapping("/{id}")
    fun update(@PathVariable id: Long, @RequestBody request: UpdateAgentRequest) {
        own(id)
    }

    @PostMapping("/me/telegram/link")
    fun requestTelegramLink() {
        current.agent()
    }

    @DeleteMapping("/me/telegram")
    fun disconnectTelegram() {
        current.agent()
    }

    private fun own(id: Long): Agent =
        current.agent().takeIf { it.id == id } ?: throw NotFoundException(ErrorCode.AGENT_NOT_FOUND)
}

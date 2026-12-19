package com.wutsi.ndopify.demo.endpoint

import com.wutsi.ndopify.agent.dto.AgentStatsPeriod
import com.wutsi.ndopify.agent.dto.GetAgentResponse
import com.wutsi.ndopify.agent.dto.GetAgentStatsResponse
import com.wutsi.ndopify.agent.dto.UpdateAgentRequest
import com.wutsi.ndopify.demo.world.Persona
import com.wutsi.ndopify.error.dto.ErrorCode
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
 * only: another id is a `404`. A write answers what the server answers on success and changes nothing.
 */
@RestController
@RequestMapping("/v1/agents")
class AgentEndpoints(private val current: CurrentPersona) {
    @GetMapping("/me")
    fun me(): GetAgentResponse = GetAgentResponse(agent = current.get().agent)

    @GetMapping("/{id}")
    fun get(@PathVariable id: Long): GetAgentResponse = GetAgentResponse(agent = own(id).agent)

    @GetMapping("/{id}/stats")
    fun stats(
        @PathVariable id: Long,
        @RequestParam(required = false) period: AgentStatsPeriod?,
    ): GetAgentStatsResponse {
        own(id)
        return GetAgentStatsResponse(period = period ?: AgentStatsPeriod.LAST_12_MONTHS)
    }

    @PostMapping("/{id}")
    fun update(@PathVariable id: Long, @RequestBody request: UpdateAgentRequest) {
        own(id)
    }

    @PostMapping("/me/telegram/link")
    fun requestTelegramLink() {
        current.get()
    }

    @DeleteMapping("/me/telegram")
    fun disconnectTelegram() {
        current.get()
    }

    private fun own(id: Long): Persona =
        current.get().takeIf { it.agent.id == id } ?: throw NotFoundException(ErrorCode.AGENT_NOT_FOUND)
}

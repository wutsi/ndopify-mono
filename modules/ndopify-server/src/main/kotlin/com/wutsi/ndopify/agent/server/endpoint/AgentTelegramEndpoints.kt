package com.wutsi.ndopify.agent.server.endpoint

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.agent.server.service.AgentTelegramService
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.security.server.service.CallerService
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/**
 * The signed-in agent's Telegram connection. Every call resolves the agent from the caller's token: no request names
 * an agent id, so one agent can never reach another's chat or link.
 */
@RestController
@RequestMapping("/v1/agents/me/telegram")
class AgentTelegramEndpoints(
    private val callerService: CallerService,
    private val agentService: AgentService,
    private val telegramService: AgentTelegramService,
) {
    /**
     * E-mails the caller's agent a connection link. 404 AGENT_NOT_FOUND when the caller has no agent, and 409
     * AGENT_TELEGRAM_ALREADY_CONNECTED when its chat is already linked (no e-mail then).
     */
    @PostMapping("/link")
    fun requestLink() {
        telegramService.requestLink(agent())
    }

    /**
     * Removes the agent's Telegram link; its notifications go back to e-mail, and it may link another chat with a new
     * link. 404 AGENT_NOT_FOUND when the caller has no agent. Idempotent: 204 even when the agent isn't connected, so a
     * stale tab or a double post has no error.
     */
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun disconnect() {
        telegramService.disconnect(agent())
    }

    private fun agent(): AgentEntity {
        val partyId = callerService.findPartyIdOrNull(callerService.getPrincipal())
            ?: throw NotFoundException(Error(ErrorCode.AGENT_NOT_FOUND))
        return agentService.findByPartyIdOrNull(partyId)
            ?: throw NotFoundException(Error(ErrorCode.AGENT_NOT_FOUND))
    }
}

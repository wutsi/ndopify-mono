package com.wutsi.ndopify.npc.client.ndopify

import com.wutsi.ndopify.agent.dto.Agent
import com.wutsi.ndopify.agent.dto.AgentStatsPeriod
import com.wutsi.ndopify.agent.dto.CreateAgentRequest
import com.wutsi.ndopify.agent.dto.CreateAgentResponse
import com.wutsi.ndopify.agent.dto.GetAgentResponse
import com.wutsi.ndopify.agent.dto.GetAgentStatsResponse
import com.wutsi.ndopify.agent.dto.UpdateAgentRequest
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.RestClient
import org.springframework.web.client.body

/**
 * Client for the ndopify-server agent endpoints (`/v1/agents`).
 * Agents are tenant-scoped: the `X-Tenant-ID` header (see `RestConfiguration`) decides which tenant a new agent
 * joins.
 */
@Service
class NdAgentClient(
    @Value("\${ndopify.server.api.base-url}") baseUrl: String,

    builder: RestClient.Builder,
) {
    private val rest: RestClient = builder
        .baseUrl(baseUrl)
        .build()

    /**
     * Registers an agent: the server creates its party, user, payment method and KYC case, then e-mails a welcome.
     * Fails with a 409 `AGENT_ALREADY_EXISTS` when [CreateAgentRequest.email] already belongs to an agent.
     */
    fun create(request: CreateAgentRequest): CreateAgentResponse =
        rest.post()
            .uri("/v1/agents")
            .body(request)
            .retrieve()
            .body<CreateAgentResponse>()
            ?: CreateAgentResponse()

    /**
     * The signed-in agent, resolved by ndopify-server from the access token; null when the caller has no party or isn't
     * an agent (404). Every other error propagates: only "not an agent" means "sign in again".
     */
    fun me(): Agent? =
        try {
            rest.get()
                .uri("/v1/agents/me")
                .retrieve()
                .body<GetAgentResponse>()
                ?.agent
        } catch (ex: HttpClientErrorException) {
            if (ex.statusCode == HttpStatus.NOT_FOUND) null else throw ex
        }

    /** The agent [id]; null when the server doesn't know it (404). Every other error propagates. */
    fun get(id: Long): Agent? =
        try {
            rest.get()
                .uri("/v1/agents/{id}", id)
                .retrieve()
                .body<GetAgentResponse>()
                ?.agent
        } catch (ex: HttpClientErrorException) {
            if (ex.statusCode == HttpStatus.NOT_FOUND) null else throw ex
        }

    /**
     * The agent's [period] stats per transaction type (`GET /v1/agents/{id}/stats`). While an older server may still
     * be deployed, a 404 from `/stats` retries the deprecated `/performance` alias with the same period; a 404 from
     * the alias and any other error propagate to the caller's unavailable fallback.
     */
    fun stats(agentId: Long, period: AgentStatsPeriod): GetAgentStatsResponse =
        try {
            getStats(agentId, period, "/v1/agents/{id}/stats")
        } catch (ex: HttpClientErrorException) {
            if (ex.statusCode == HttpStatus.NOT_FOUND) {
                getStats(agentId, period, "/v1/agents/{id}/performance")
            } else {
                throw ex
            }
        }

    private fun getStats(agentId: Long, period: AgentStatsPeriod, path: String): GetAgentStatsResponse =
        rest.get()
            .uri("$path?period={period}", agentId, period.name)
            .retrieve()
            .body<GetAgentStatsResponse>()
            ?: GetAgentStatsResponse()

    /** Updates the agent's profile: a null field is left unchanged, so an empty biography is sent as `""`. */
    fun update(id: Long, request: UpdateAgentRequest) {
        rest.post()
            .uri("/v1/agents/{id}", id)
            .body(request)
            .retrieve()
            .toBodilessEntity()
    }

    /** Asks the server to e-mail a Telegram connection link to the signed-in agent. */
    fun requestTelegramLink() {
        rest.post()
            .uri("/v1/agents/me/telegram/link")
            .retrieve()
            .toBodilessEntity()
    }

    /** Removes the signed-in agent's Telegram link: its notifications go back to e-mail. */
    fun disconnectTelegram() {
        rest.delete()
            .uri("/v1/agents/me/telegram")
            .retrieve()
            .toBodilessEntity()
    }
}

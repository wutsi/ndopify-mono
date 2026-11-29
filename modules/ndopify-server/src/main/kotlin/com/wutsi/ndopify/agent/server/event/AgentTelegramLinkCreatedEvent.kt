package com.wutsi.ndopify.agent.server.event

/**
 * Published by [com.wutsi.ndopify.agent.server.service.AgentTelegramService.requestLink], inside its transaction.
 * [token] is the clear single-use link token, so [toString] masks it: it must never end up in a log, and only the
 * e-mailed deep link carries it. [tenantId] is the request's tenant, since the listener runs on a thread that has none.
 */
data class AgentTelegramLinkCreatedEvent(
    val tenantId: Long,
    val agentId: Long,
    val token: String,
    val ttlMinutes: Long,
) {
    override fun toString() =
        "AgentTelegramLinkCreatedEvent(tenantId=$tenantId, agentId=$agentId, token=******, ttlMinutes=$ttlMinutes)"
}

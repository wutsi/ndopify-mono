package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.mandate.server.dao.AgentConversationRepository
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.mandate.server.domain.AgentConversationEntity
import com.wutsi.ndopify.mandate.server.mail.MandateMailLabels
import com.wutsi.ndopify.platform.mail.MailService
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** One agent's conversation about one mandate: its fixed subject and this message's threading ids (no angle brackets). */
data class AgentConversation(
    val subject: String,
    val messageId: String,
    /** Null on the conversation's first message. */
    val inReplyTo: String?,
    /** Empty on the conversation's first message. */
    val references: List<String>,
)

/**
 * Opens (or continues) an agent's e-mail conversation about a mandate. The first e-mail actually sent stores the
 * conversation's subject (`T_AGENT_CONVERSATION`) and carries the pinned root id `agent-<tenant>-<agent>-<mandate>@<domain>`;
 * every later one keeps that subject and answers the recorded `Message-ID` (the id the relay assigned the first
 * message) or the pinned root when none was captured. One row per (agent, mandate): two agents offered the same
 * mandate have two conversations, and one agent following two customers has two.
 *
 * `of` locks the mandate row: it is the only first-message creation point, and the lock serializes two e-mails racing
 * for the same mandate; the unique (agent_id, mandate_id) key is the backstop. The mail itself is sent by the caller
 * after `of` returns, so no SMTP call is made under the lock. Runs in its own transaction so the subject is committed
 * before the message reaches an inbox.
 */
@Service
class AgentConversationService(
    private val dao: AgentConversationRepository,
    private val mandateDao: MandateRepository,
    private val customerService: CustomerService,
    private val tenantService: TenantService,
    private val mailService: MailService,
) {
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    fun of(agentId: Long, mandateId: Long): AgentConversation {
        val mandate = mandateDao.findByIdForUpdate(mandateId)
            ?: throw IllegalStateException("Mandate#$mandateId not found")
        dao.findByAgentIdAndMandateId(agentId, mandateId)?.let { return continueFrom(it) }

        val customer = customerService.findByIdOrNull(mandate.customerId)
            ?: throw IllegalStateException("Customer#${mandate.customerId} not found")
        val tenant = tenantService.findByIdOrNull(mandate.tenantId!!)
            ?: throw IllegalStateException("Tenant#${mandate.tenantId} not found")
        val subject = MandateMailLabels.agentConversationSubject(mandate, customer.party.fullName(), tenant.name)
        val saved = dao.save(
            AgentConversationEntity(
                agentId = agentId,
                mandateId = mandateId,
                subject = subject,
            ),
        )
        return root(saved, mandate.tenantId!!)
    }

    /**
     * Stores the id the relay assigned the conversation's first message, once. `null` (a relay that named none) writes
     * nothing. Runs in its own transaction on purpose: the message may already be in the agent's inbox, so the caller's
     * later rollback must not erase the root the next messages will reference. A lost race leaves the first recorded id
     * in place (CAS).
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    fun recordRoot(agentId: Long, mandateId: Long, messageId: String?) {
        if (messageId == null) return
        dao.markMessageId(agentId, mandateId, messageId)
    }

    private fun root(row: AgentConversationEntity, tenantId: Long) = AgentConversation(
        subject = row.subject,
        messageId = pinned(tenantId, row.agentId, row.mandateId),
        inReplyTo = null,
        references = emptyList(),
    )

    private fun continueFrom(row: AgentConversationEntity): AgentConversation {
        val tenantId = row.tenantId ?: throw IllegalStateException("AgentConversation#${row.id} has no tenant")
        val root = row.messageId ?: pinned(tenantId, row.agentId, row.mandateId)
        return AgentConversation(
            subject = row.subject,
            messageId = "agent-$tenantId-${row.agentId}-${row.mandateId}-${UUID.randomUUID()}@${mailService.fromDomain}",
            inReplyTo = root,
            references = listOf(root),
        )
    }

    private fun pinned(tenantId: Long, agentId: Long, mandateId: Long) =
        "agent-$tenantId-$agentId-$mandateId@${mailService.fromDomain}"
}

package com.wutsi.ndopify.mandate.server.domain

import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.TenantId
import java.util.Date

/**
 * One agent's e-mail conversation about one mandate. Opened by the first e-mail actually sent about the mandate, which
 * stores the conversation's [subject] and is the conversation's root; every later agent e-mail about the same mandate
 * keeps that subject and answers [messageId]. Two agents offered the same mandate have one row each.
 */
@Entity
@Table(name = "T_AGENT_CONVERSATION")
data class AgentConversationEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    // Left unset (null) on construction so Hibernate's TenantIdGeneration can populate it from the current tenant
    @TenantId
    val tenantId: Long? = null,

    val agentId: Long = -1,
    val mandateId: Long = -1,

    /** The subject of the agent's e-mail conversation about the mandate, built at the first send and kept. */
    val subject: String = "",

    /**
     * The Message-ID the relay assigned the conversation's first message, captured from its 250 reply and kept:
     * every later e-mail references it. Null when the relay named none (Mailpit / GreenMail) or until the first send
     * is recorded; the pinned `agent-<tenant>-<agent>-<mandate>@<domain>` is then the fallback.
     */
    val messageId: String? = null,

    val createdAt: Date = Date(),
    val modifiedAt: Date = Date(),
)

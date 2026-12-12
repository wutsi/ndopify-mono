package com.wutsi.ndopify.contract.server.service

import com.wutsi.ndopify.agent.server.domain.AgentEntity

/**
 * What a contract's e-mails need from the mandate that owns it. Declared by the contract domain and implemented by the
 * mandate one ([com.wutsi.ndopify.mandate.server.service.MandateContractMailProvider]), so that the contract never
 * depends on the mandate. A contract with no mandate — a lease agreement — has no context.
 */
interface MandateMailProvider {
    /**
     * The e-mail context of [contractId]'s mandate, or null when no mandate is linked to the contract. A mandate's
     * answer opens (or continues) its customer conversation, as [com.wutsi.ndopify.mandate.server.service.MandateConversationService]
     * does: the first answer stores its subject.
     */
    fun of(contractId: String): MandateMail?

    /** Records the id the relay assigned to the conversation's first message; null (none assigned) records nothing. */
    fun recordRoot(contractId: String, messageId: String?)
}

/** The agent whose voice a mandate contract's customer e-mail takes, and the conversation it joins. */
data class MandateMail(
    val agent: AgentEntity?,
    val conversation: ContractConversation,
)

/** A customer conversation's fixed subject and this message's threading ids (without angle brackets). */
data class ContractConversation(
    val subject: String,
    val messageId: String,
    /** Null on the conversation's first message. */
    val inReplyTo: String?,
    /** Empty on the conversation's first message. */
    val references: List<String>,
)

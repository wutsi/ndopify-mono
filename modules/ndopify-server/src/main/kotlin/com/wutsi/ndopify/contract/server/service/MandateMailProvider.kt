package com.wutsi.ndopify.contract.server.service

import com.wutsi.ndopify.agent.server.domain.AgentEntity

/**
 * What a contract's e-mails need from the mandate that owns it. Declared by the contract domain and implemented by the
 * mandate one ([com.wutsi.ndopify.mandate.server.service.MandateContractMailProvider]), so that the contract never
 * depends on the mandate. A contract with no mandate — a lease agreement — has no context.
 */
interface MandateMailProvider {
    /**
     * The e-mail context of [contractId]'s mandate, or null when no mandate is linked to the contract: the agent in
     * whose voice a mandate contract's customer e-mail is written (when the mandate has one) and the suffix the
     * contract's subject ends with (` · mandat <id>`).
     */
    fun of(contractId: String): MandateMail?
}

/** A mandate contract's e-mail context: the agent whose voice it takes, and the mandat suffix of its subject. */
data class MandateMail(
    val agent: AgentEntity?,
    /** ` · mandat <id>`, built by the mandate domain; a lease agreement has no context and no suffix. */
    val subjectSuffix: String,
)

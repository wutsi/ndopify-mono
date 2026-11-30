package com.wutsi.ndopify.mandate.server.dao

import com.wutsi.ndopify.mandate.server.domain.AgentConversationEntity
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.CrudRepository
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional

@Repository
interface AgentConversationRepository : CrudRepository<AgentConversationEntity, Long> {
    fun findByAgentIdAndMandateId(agentId: Long, mandateId: Long): AgentConversationEntity?

    /**
     * Stores the id the relay assigned the conversation's first message once. A bulk update on purpose: it skips any
     * version check and is atomic; 0 when another e-mail recorded one first, which is then the root to use.
     */
    @Transactional
    @Modifying
    @Query(
        "UPDATE AgentConversationEntity c SET c.messageId = :messageId " +
            "WHERE c.agentId = :agentId AND c.mandateId = :mandateId AND c.messageId IS NULL",
    )
    fun markMessageId(agentId: Long, mandateId: Long, messageId: String): Int
}

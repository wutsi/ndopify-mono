package com.wutsi.ndopify.agent.server.dao

import com.wutsi.ndopify.agent.server.domain.AgentTelegramAttemptEntity
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.CrudRepository
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository

@Repository
interface AgentTelegramAttemptRepository : CrudRepository<AgentTelegramAttemptEntity, Long> {
    fun findByChatId(chatId: Long): AgentTelegramAttemptEntity?

    /**
     * Locks the counter as it is loaded: a wrong link counts on it, and Hibernate wouldn't refresh an instance it
     * already has (two links sent in parallel must not both read the same count).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM AgentTelegramAttemptEntity e WHERE e.chatId = :chatId")
    fun findByChatIdForUpdate(@Param("chatId") chatId: Long): AgentTelegramAttemptEntity?
}

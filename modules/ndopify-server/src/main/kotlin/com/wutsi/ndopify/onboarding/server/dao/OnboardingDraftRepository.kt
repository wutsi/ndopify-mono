package com.wutsi.ndopify.onboarding.server.dao

import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftEntity
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.CrudRepository
import org.springframework.stereotype.Repository
import java.util.Date

@Repository
interface OnboardingDraftRepository : CrudRepository<OnboardingDraftEntity, Long> {
    fun findByAgentId(agentId: Long): OnboardingDraftEntity?

    fun findByModifiedAtBefore(at: Date): List<OnboardingDraftEntity>

    /**
     * Locks the draft's row until the end of the transaction, serializing two confirmations of the same draft: the
     * second waits, then sees the draft already deleted and creates nothing.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM OnboardingDraftEntity d WHERE d.id = :id")
    fun findByIdForUpdate(id: Long): OnboardingDraftEntity?
}

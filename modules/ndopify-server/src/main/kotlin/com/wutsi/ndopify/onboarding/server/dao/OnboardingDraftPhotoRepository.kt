package com.wutsi.ndopify.onboarding.server.dao

import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftPhotoEntity
import org.springframework.data.repository.CrudRepository
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional

@Repository
interface OnboardingDraftPhotoRepository : CrudRepository<OnboardingDraftPhotoEntity, Long> {
    /** The draft's photos in the order they were sent (by creation/id). */
    fun findByDraftIdOrderById(draftId: Long): List<OnboardingDraftPhotoEntity>

    fun countByDraftId(draftId: Long): Long

    @Transactional
    fun deleteByDraftId(draftId: Long)
}

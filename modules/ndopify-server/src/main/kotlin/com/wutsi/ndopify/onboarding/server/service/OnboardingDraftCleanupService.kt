package com.wutsi.ndopify.onboarding.server.service

import com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftPhotoRepository
import com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftRepository
import jakarta.transaction.Transactional
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.time.Clock
import java.util.Date

/**
 * Purges the onboarding drafts abandoned past their TTL, so their temporary owner data and property photos do not
 * stay in the database or storage. The repositories are tenant-filtered (`@TenantId`): each run only considers the
 * current tenant's drafts. A draft's photo rows are deleted with it and its stored files are deleted best-effort
 * only after the purge transaction commits; a storage failure is logged with counts only and never fails the purge.
 */
@Service
class OnboardingDraftCleanupService(
    private val draftDao: OnboardingDraftRepository,
    private val draftPhotoDao: OnboardingDraftPhotoRepository,
    private val photoService: OnboardingPhotoService,
    private val clock: Clock,
    @param:Value("\${ndopify.onboarding.draft.ttl-hours}") private val ttlHours: Long,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(OnboardingDraftCleanupService::class.java)
        private const val MILLIS_PER_HOUR = 3_600_000L
    }

    /**
     * Deletes the drafts last modified more than [ttlHours] hours ago (with their photo rows) and their stored photo
     * files after commit, and returns how many drafts were deleted. Only the count is logged, never the drafts'
     * personal data or a photo path.
     */
    @Transactional
    fun expire(): Int {
        val cutoff = Date(clock.millis() - ttlHours * MILLIS_PER_HOUR)
        val expired = draftDao.findByModifiedAtBefore(cutoff)
        val paths = mutableListOf<String>()
        expired.forEach { draft ->
            val draftId = draft.id ?: return@forEach
            paths += draftPhotoDao.findByDraftIdOrderById(draftId).map { it.path }
            draftPhotoDao.deleteByDraftId(draftId)
        }
        draftDao.deleteAll(expired)
        val deleteFiles = { photoService.deleteStored(paths) }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(object : TransactionSynchronization {
                override fun afterCommit() {
                    deleteFiles()
                }
            })
        } else {
            deleteFiles()
        }
        LOGGER.info("Expired ${expired.size} onboarding draft(s)")
        return expired.size
    }
}

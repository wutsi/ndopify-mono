package com.wutsi.ndopify.onboarding.server.service

import com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftRepository
import jakarta.transaction.Transactional
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.time.Clock
import java.util.Date

/**
 * Purges the onboarding drafts abandoned past their TTL, so their temporary owner data does not stay in the database.
 * The repository is tenant-filtered (`@TenantId`): each run only considers the current tenant's drafts.
 */
@Service
class OnboardingDraftCleanupService(
    private val draftDao: OnboardingDraftRepository,
    private val clock: Clock,
    @param:Value("\${ndopify.onboarding.draft.ttl-hours}") private val ttlHours: Long,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(OnboardingDraftCleanupService::class.java)
        private const val MILLIS_PER_HOUR = 3_600_000L
    }

    /**
     * Deletes the drafts last modified more than [ttlHours] hours ago and returns how many were deleted. Only the
     * count is logged, never the drafts' personal data.
     */
    @Transactional
    fun expire(): Int {
        val cutoff = Date(clock.millis() - ttlHours * MILLIS_PER_HOUR)
        val expired = draftDao.findByModifiedAtBefore(cutoff)
        draftDao.deleteAll(expired)
        LOGGER.info("Expired ${expired.size} onboarding draft(s)")
        return expired.size
    }
}

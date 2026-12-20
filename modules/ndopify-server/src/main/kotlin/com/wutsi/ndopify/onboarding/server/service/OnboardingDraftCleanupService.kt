package com.wutsi.ndopify.onboarding.server.service

import com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftRepository
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftPolicy
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.time.Clock
import java.util.Date

/**
 * Purges the onboarding drafts abandoned past their tenant's configured expiry window, so their temporary owner data
 * and property photos do not stay in the database or storage. The repositories are tenant-filtered (`@TenantId`):
 * each run only considers the current tenant's drafts. Every expired draft is discarded through
 * [OnboardingDraftDiscardService] in its own committed transaction, so its photo rows cascade and its stored files are
 * removed after commit; one draft failure is logged with ids only and the run continues, while a storage failure is
 * logged with counts only.
 */
@Service
class OnboardingDraftCleanupService(
    private val draftDao: OnboardingDraftRepository,
    private val discardService: OnboardingDraftDiscardService,
    private val clock: Clock,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(OnboardingDraftCleanupService::class.java)
    }

    /**
     * Discards the drafts of [tenant] last modified strictly before its expiry cutoff and returns how many drafts
     * were purged. A draft failure does not stop the others; only the count and failing draft ids are logged, never
     * personal data or a photo path.
     */
    fun expire(tenant: TenantEntity): Int {
        val cutoff = OnboardingDraftPolicy.cutoff(tenant, Date(clock.millis()))
        val expired = draftDao.findByModifiedAtBefore(cutoff)
        var purged = 0
        expired.forEach { draft ->
            val draftId = draft.id ?: return@forEach
            try {
                discardService.discard(draftId)
                purged++
            } catch (ex: Exception) {
                LOGGER.warn("Failed to purge expired onboarding draft#{} ({})", draftId, ex.javaClass.simpleName)
            }
        }
        LOGGER.info("Expired $purged onboarding draft(s)")
        return purged
    }
}

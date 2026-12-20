package com.wutsi.ndopify.onboarding.server.job

import com.wutsi.ndopify.onboarding.server.service.OnboardingDraftCleanupService
import com.wutsi.ndopify.platform.logger.DefaultKVLogger
import com.wutsi.ndopify.platform.logger.KVLoggerThreadLocal
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service

/**
 * The onboarding's jobs, for each active tenant. Drafts are tenant-scoped (`@TenantId`), and a scheduler thread has
 * no tenant of its own: each tenant is processed with it set in [TenantContext], removed afterwards since the
 * scheduler threads are reused. The tenant row itself carries the onboarding draft expiry window.
 */
@Service
class OnboardingJobs(
    private val cleanupService: OnboardingDraftCleanupService,
    private val tenantService: TenantService,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(OnboardingJobs::class.java)
    }

    /** Purges the onboarding drafts abandoned past each tenant's configured expiry window. */
    @Scheduled(cron = "\${ndopify.onboarding.draft.expire.cron}")
    fun expireDrafts() {
        forEachTenant("expire-drafts") { tenant -> cleanupService.expire(tenant) }
    }

    private fun forEachTenant(name: String, block: (TenantEntity) -> Int) {
        tenantService.search(true).forEach { tenant ->
            val tenantId = tenant.id!!
            // The scheduler thread has no request logger: install one, so the cleanup's KV fields are emitted
            val logger = DefaultKVLogger()
            KVLoggerThreadLocal.set(logger)
            try {
                TenantContext.set(tenantId)
                logger.add("job", "OnboardingJobs.$name")
                logger.add("tenant_id", tenantId)
                val count = block(tenant)
                logger.add("count", count)
                LOGGER.info("Tenant#$tenantId - OnboardingJobs.$name() completed: $count draft(s)")
            } catch (ex: Exception) {
                // A tenant failing must not prevent the others to be processed
                logger.setException(ex)
                LOGGER.warn("Tenant#$tenantId - OnboardingJobs.$name() failed", ex)
            } finally {
                logger.log()
                TenantContext.remove()
                KVLoggerThreadLocal.remove()
            }
        }
    }
}

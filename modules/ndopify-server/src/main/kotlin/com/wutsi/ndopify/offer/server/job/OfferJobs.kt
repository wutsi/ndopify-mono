package com.wutsi.ndopify.offer.server.job

import com.wutsi.ndopify.offer.server.service.OfferAnswerService
import com.wutsi.ndopify.offer.server.service.OfferEmailService
import com.wutsi.ndopify.offer.server.service.OfferFinalPdfService
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.refdata.server.service.TenantService
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service

/**
 * The offers' jobs, for each active tenant, as `ContractJobs`. Offers are tenant-scoped (`@TenantId`), and a scheduler
 * thread has no tenant of its own: each tenant is processed with it set in [TenantContext], removed afterwards since
 * the scheduler threads are reused. A tenant failing is logged and doesn't stop the others.
 */
@Service
class OfferJobs(
    private val service: OfferAnswerService,
    private val finalPdfService: OfferFinalPdfService,
    private val emailService: OfferEmailService,
    private val tenantService: TenantService,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(OfferJobs::class.java)
    }

    /**
     * Closes as `EXPIRED` the offers still awaiting their buyer past their deadline, or their owner past his
     * ([OfferAnswerService.expireDue]: each one locked and re-checked in its own transaction, so a signature, a
     * refusal, a relay or a withdrawal racing the job wins and is left alone), and tells their agents.
     * `ndopify.offer.expire.cron`.
     */
    @Scheduled(cron = "\${ndopify.offer.expire.cron}")
    fun expire() {
        forEachTenant("expire") { service.expireDue() }
    }

    /**
     * Generates and e-mails the final PDF of the offers the owner answered but whose listener run was lost
     * (a failure, a server stop): each offer's first recorded copy wins, so a PDF already generated is never
     * regenerated nor re-sent ([OfferFinalPdfService.generateMissing]). `ndopify.offer.final-pdf.cron`.
     */
    @Scheduled(cron = "\${ndopify.offer.final-pdf.cron}")
    fun finalPdf() {
        forEachTenant("finalPdf") { finalPdfService.generateMissing() }
    }

    /**
     * Sends again the offers' e-mails that never left: each side's offers still waiting before their deadline whose
     * last attempt is older than `ndopify.offer.email-retry.min-interval` ([OfferEmailService.retryFailed]).
     * `ndopify.offer.email-retry.cron`.
     */
    @Scheduled(cron = "\${ndopify.offer.email-retry.cron}")
    fun emailRetry() {
        forEachTenant("emailRetry") { emailService.retryFailed() }
    }

    private fun forEachTenant(job: String, run: () -> Int) {
        tenantService.search(true).forEach { tenant ->
            val tenantId = tenant.id!!
            try {
                TenantContext.set(tenantId)
                val count = run()
                LOGGER.info("Tenant#$tenantId - OfferJobs.$job() completed: $count offer(s)")
            } catch (ex: Exception) {
                // A tenant failing must not prevent the others to be processed
                LOGGER.warn("Tenant#$tenantId - OfferJobs.$job() failed", ex)
            } finally {
                TenantContext.remove()
            }
        }
    }
}

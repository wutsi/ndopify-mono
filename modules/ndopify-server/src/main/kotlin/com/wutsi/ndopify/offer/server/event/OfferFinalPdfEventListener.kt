package com.wutsi.ndopify.offer.server.event

import com.wutsi.ndopify.offer.server.service.OfferFinalPdfService
import com.wutsi.ndopify.platform.logger.DefaultKVLogger
import com.wutsi.ndopify.platform.logger.KVLoggerThreadLocal
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener

/**
 * Generates and e-mails an offer's final PDF once the owner's answer is committed, so nothing goes out for a
 * rolled-back answer and the request doesn't wait for the rendering or SMTP. Only the owner's outcomes
 * (`OWNER_APPROVED`, `OWNER_REFUSED` — a relayed refusal included) generate one; a buyer's signature, refusal
 * or expiry never does. That thread has no request: the tenant and a logger are set on it for the call, and
 * removed afterwards since the executor threads are reused. A failure is only logged (ids and the outcome
 * only) — `OfferJobs.finalPdf` catches the run up.
 */
@Component
class OfferFinalPdfEventListener(private val service: OfferFinalPdfService) {
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onAnswered(event: OfferAnsweredEvent) {
        if (event.outcome !in setOf(OfferOwnerOutcome.OWNER_APPROVED, OfferOwnerOutcome.OWNER_REFUSED)) return

        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", OfferAnsweredEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("offer_id", event.offerId)
            logger.add("outcome", event.outcome)

            val generated = service.generate(event.offerId) != null
            logger.add("final_pdf", generated)
            logger.add("success", generated)
        } catch (ex: Exception) {
            logger.add("success", false)
            logger.setException(ex)
        } finally {
            logger.log()
            TenantContext.remove()
            KVLoggerThreadLocal.remove()
        }
    }
}

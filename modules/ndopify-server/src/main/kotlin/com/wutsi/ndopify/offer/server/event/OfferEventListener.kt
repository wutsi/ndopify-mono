package com.wutsi.ndopify.offer.server.event

import com.wutsi.ndopify.offer.server.service.OfferSendService
import com.wutsi.ndopify.platform.logger.DefaultKVLogger
import com.wutsi.ndopify.platform.logger.KVLoggerThreadLocal
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener

@Component
class OfferEventListener(private val sendService: OfferSendService) {
    /**
     * E-mails the buyer his offer's link once the send is committed, so nothing goes out for a rolled-back send and
     * the agent doesn't wait for SMTP. That thread has no request: the tenant and a logger are set on it for the call,
     * and removed afterwards since the executor threads are reused. A failure is only logged (ids only) — the offer is
     * already sent, and the agent can tell his customer himself.
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onSent(event: OfferSentEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", OfferSentEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("offer_id", event.offerId)

            val sent = sendService.sendSentEmail(event.offerId)
            logger.add("email_sent", sent)
            logger.add("success", true)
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

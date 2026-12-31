package com.wutsi.ndopify.offer.server.event

import com.wutsi.ndopify.mandate.server.event.MandateClosedEvent
import com.wutsi.ndopify.offer.server.service.MandateClosureMailService
import com.wutsi.ndopify.platform.logger.DefaultKVLogger
import com.wutsi.ndopify.platform.logger.KVLoggerThreadLocal
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener

/**
 * E-mails a closed mandate's agent the closure e-mail once the closing commits (#941, PRD-009 §5.2): nothing goes
 * out for a rolled-back closing or a cancellation (the mail service skips a mandate that is not CLOSED), and the
 * closing request doesn't wait for SMTP. A failed send is logged and never retried — the mandate is already closed and
 * the recorded Earned commission is the record. That thread has no request: the tenant and a logger are set on it for
 * the call, and removed afterwards since the executor threads are reused.
 */
@Component
class MandateClosureEventListener(
    private val mailService: MandateClosureMailService,
) {
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onMandateClosed(event: MandateClosedEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", MandateClosedEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("mandate_id", event.mandateId)

            val sent = mailService.send(event.mandateId)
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

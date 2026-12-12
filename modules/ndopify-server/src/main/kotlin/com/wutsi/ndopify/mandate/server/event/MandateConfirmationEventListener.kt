package com.wutsi.ndopify.mandate.server.event

import com.wutsi.ndopify.mandate.server.mail.MandateConfirmationMailet
import com.wutsi.ndopify.platform.logger.DefaultKVLogger
import com.wutsi.ndopify.platform.logger.KVLoggerThreadLocal
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener

/**
 * Sends the French confirmation e-mail once the mandate is committed, so nothing goes out for a rolled-back submission.
 * The executor thread has no request: it sets the tenant and a logger for the call, logs ids only (never the token nor
 * the address), and removes both afterwards since the threads are reused. A failure is logged, never rethrown.
 */
@Component
class MandateConfirmationEventListener(
    private val mailet: MandateConfirmationMailet,
) {
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onRequested(event: MandateConfirmationRequestedEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", MandateConfirmationRequestedEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("mandate_id", event.mandateId)

            mailet.send(event.mandateId, event.token)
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

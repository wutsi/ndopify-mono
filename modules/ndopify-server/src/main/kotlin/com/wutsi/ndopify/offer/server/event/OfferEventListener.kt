package com.wutsi.ndopify.offer.server.event

import com.wutsi.ndopify.offer.server.service.OfferAnswerService
import com.wutsi.ndopify.offer.server.service.OfferHandoffService
import com.wutsi.ndopify.offer.server.service.OfferSendService
import com.wutsi.ndopify.platform.logger.DefaultKVLogger
import com.wutsi.ndopify.platform.logger.KVLoggerThreadLocal
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener

@Component
class OfferEventListener(
    private val sendService: OfferSendService,
    private val answerService: OfferAnswerService,
    private val handoffService: OfferHandoffService,
) {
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

    /**
     * Tells the search agent how its buyer answered — signed, refused, or let the deadline pass — once the closing is
     * committed, so nothing goes out for a rolled-back one; the buyer's request and the expiry job don't wait for
     * Telegram or SMTP. An owner outcome is published on the same event for the handoff's own notifications and leaves
     * the buyer's path untouched. Set up as [onSent]; a failure is only logged (ids and the outcome only).
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onAnswered(event: OfferAnsweredEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", OfferAnsweredEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("offer_id", event.offerId)
            logger.add("outcome", event.outcome)

            if (event.outcome is OfferAnswerOutcome) {
                val notified = answerService.notifyAnswered(event.offerId, event.outcome)
                logger.add("agent_notified", notified)
            }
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

    /**
     * Tells the listing's agent (B) that a forwarded offer reached him, once the forward is committed, so nothing goes
     * out for a rolled-back one. Set up as [onSent]; a failure is only logged (ids only).
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onForwarded(event: OfferForwardedEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", OfferForwardedEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("offer_id", event.offerId)

            val notified = handoffService.notifyForwarded(event.offerId)
            logger.add("agent_notified", notified)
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

    /**
     * E-mails the owner the offer's link once it reached him, so nothing goes out for a rolled-back transmit and B
     * doesn't wait for SMTP. Set up as [onSent]; a failure is only logged (ids only).
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onTransmitted(event: OfferTransmittedEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", OfferTransmittedEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("offer_id", event.offerId)

            val sent = handoffService.notifyTransmitted(event.offerId)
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

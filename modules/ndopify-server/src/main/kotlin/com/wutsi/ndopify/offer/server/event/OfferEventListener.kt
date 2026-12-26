package com.wutsi.ndopify.offer.server.event

import com.wutsi.ndopify.offer.server.domain.OfferEmailSide
import com.wutsi.ndopify.offer.server.service.OfferAnswerService
import com.wutsi.ndopify.offer.server.service.OfferEmailService
import com.wutsi.ndopify.offer.server.service.OfferHandoffService
import com.wutsi.ndopify.platform.logger.DefaultKVLogger
import com.wutsi.ndopify.platform.logger.KVLoggerThreadLocal
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener

@Component
class OfferEventListener(
    private val emailService: OfferEmailService,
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

            val sent = emailService.send(event.offerId, OfferEmailSide.BUYER)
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
     * Sends the waiting customer's e-mail the Agent asked for again, once the resend is committed, so the Agent
     * doesn't wait for SMTP; the attempt was claimed by the resend's transaction. Set up as [onSent]; a failure is only
     * logged (ids and the side only) and leaves the attempt recorded, so the retry job sends it again (#920).
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onEmailResent(event: OfferEmailResentEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", OfferEmailResentEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("offer_id", event.offerId)
            logger.add("side", event.side.name)

            val sent = emailService.deliver(event.offerId, event.side)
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
     * Tells the agent(s) how the offer was answered once the closing is committed, so nothing goes out for a rolled-back
     * one; the request and the expiry job don't wait for Telegram or SMTP. [OfferAnsweredNotifier] routes it: a buyer's
     * outcome to the search agent, the owner's to both agents, a relayed refusal to the search agent only. Set up as
     * [onSent]; a failure is only logged (ids and the outcome only).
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
            logger.add("relayed", event.relayed)

            val notified = answerService.notifyAnswered(event.offerId, event.outcome, event.relayed)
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
     * Tells the listing's agent (B) where a buyer-signed offer was handed, once the handoff is committed, so nothing
     * goes out for a rolled-back one. Set up as [onSent]; a failure is only logged (ids only).
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onHandedOff(event: OfferHandedOffEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", OfferHandedOffEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("offer_id", event.offerId)
            logger.add("to_owner", event.toOwner)

            val notified = handoffService.notifyHandedOff(event.offerId, event.toOwner)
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
     * Tells the listing's agent (B) that the buyer's agent withdrew the forwarded offer, once the withdrawal is
     * committed, so nothing goes out for a rolled-back one. Set up as [onSent]; a failure is only logged (ids only).
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onWithdrawn(event: OfferWithdrawnEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", OfferWithdrawnEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("offer_id", event.offerId)

            val notified = handoffService.notifyWithdrawn(event.offerId)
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

            val sent = emailService.send(event.offerId, OfferEmailSide.OWNER)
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

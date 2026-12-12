package com.wutsi.ndopify.visit.server.event

import com.wutsi.ndopify.platform.logger.DefaultKVLogger
import com.wutsi.ndopify.platform.logger.KVLoggerThreadLocal
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.visit.server.service.VisitNotificationService
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener

/**
 * The visit domain's asynchronous work: the notifications (e-mails, Telegram), once the change is committed. The
 * executor thread has no request,
 * so the tenant and a logger are set on it for the duration of the call, and removed afterwards since the threads are
 * reused. A failure is logged, never rethrown.
 */
@Component
class VisitEventListener(
    private val service: VisitNotificationService,
) {
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onVisitRequested(event: VisitRequestedEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", VisitRequestedEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("visit_id", event.visitId)

            service.sendRequestedNotification(event.visitId)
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

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onVisitConfirmed(event: VisitConfirmedEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", VisitConfirmedEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("visit_id", event.visitId)

            service.sendConfirmedEmails(event.visitId)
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

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onVisitCompleted(event: VisitCompletedEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", VisitCompletedEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("visit_id", event.visitId)

            service.sendCompletedEmail(event.visitId)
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

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onVisitFeedbackSent(event: VisitFeedbackSentEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", VisitFeedbackSentEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("visit_id", event.visitId)

            service.sendFeedbackNotification(event.visitId)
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

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onVisitNoShow(event: VisitNoShowEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", VisitNoShowEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("visit_id", event.visitId)

            service.sendNoShowEmails(event.visitId)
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

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onVisitCancelled(event: VisitCancelledEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", VisitCancelledEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("visit_id", event.visitId)

            service.sendCancelledNotification(event.visitId)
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

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onVisitReminder(event: VisitReminderEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", VisitReminderEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("visit_id", event.visitId)

            service.sendReminderNotifications(event.visitId)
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

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onVisitExpired(event: VisitExpiredEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", VisitExpiredEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("visit_id", event.visitId)

            service.sendExpiredEmails(event.visitId)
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

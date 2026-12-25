package com.wutsi.ndopify.contract.server.event

import com.wutsi.ndopify.contract.server.service.ContractService
import com.wutsi.ndopify.contract.server.service.SignedContractService
import com.wutsi.ndopify.platform.logger.DefaultKVLogger
import com.wutsi.ndopify.platform.logger.KVLoggerThreadLocal
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener

@Component
class ContractEventListener(
    private val service: ContractService,
    private val signedContractService: SignedContractService,
) {
    /**
     * E-mails the parties the contract to sign, once the request is committed, so no e-mail goes out for a rolled-back
     * request, and the caller doesn't wait for SMTP. That thread has no request: the tenant and a logger are set on it
     * for the duration of the call, and removed afterwards since the executor threads are reused. A failure is only
     * logged — the contract is already PENDING_SIGNATURE.
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onSignatureRequested(event: ContractSignatureRequestedEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", ContractSignatureRequestedEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("contract_id", event.contractId)

            val sent = service.sendSignatureRequestEmails(event.contractId)
            logger.add("email_count", sent)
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
     * E-mails the customer and the agent a renewal that just committed: one copy per party, same thread handling as
     * [onSignatureRequested]. A failure is only logged — the renewal is already recorded.
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onRenewed(event: ContractRenewedEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", ContractRenewedEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("contract_id", event.contractId)

            val sent = service.sendRenewalEmails(event.contractId, event.renewedAt, event.validUntil)
            logger.add("email_count", sent)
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
     * E-mails the other side that a renewal was stopped: the customer when the mandate's agent stopped it, the agent
     * when a signing party did. Same thread handling as [onSignatureRequested]. A failure is only logged — the stop is
     * already recorded.
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onRenewalStopped(event: ContractRenewalStoppedEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", ContractRenewalStoppedEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("contract_id", event.contractId)

            val sent = service.sendRenewalStoppedEmails(event.contractId, event.stoppedByContractPartyId)
            logger.add("email_count", sent)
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
     * E-mails the customer and the agent the reminder that just committed: same thread handling as
     * [onSignatureRequested]. A failure is only logged — the reminder is already recorded.
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onRenewalReminder(event: ContractRenewalReminderEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", ContractRenewalReminderEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("contract_id", event.contractId)

            val sent = service.sendRenewalReminderEmails(event.contractId, event.validUntil)
            logger.add("email_count", sent)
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
     * Generates the signed PDF of the contract, once its last signature is committed, so that the signer doesn't wait
     * for it. Same thread handling as [onSignatureRequested]. A failure is only logged — the contract stays SIGNED,
     * without signed PDF, until `ContractJobs.generateSignedContent` (or `POST /v1/contracts/{id}/signed-content`)
     * generates it.
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onSigned(event: ContractSignedEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", ContractSignedEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("contract_id", event.contractId)

            val url = signedContractService.generate(event.contractId)
            logger.add("signed_content_url", url)
            logger.add("success", url != null)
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

package com.wutsi.ndopify.contract.server.event

import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.contract.server.service.ContractService
import com.wutsi.ndopify.contract.server.service.SignedContractService
import com.wutsi.ndopify.platform.logger.KVLoggerThreadLocal
import com.wutsi.ndopify.platform.tenant.TenantContext
import java.time.Instant
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ContractEventListenerTest {
    private val service = mock<ContractService>()
    private val signedContractService = mock<SignedContractService>()
    private val listener = ContractEventListener(service, signedContractService)

    private var tenantId: Long? = null

    private fun assertThreadCleaned() {
        assertNull(TenantContext.get()) // Removed: the executor threads are reused
        assertNull(KVLoggerThreadLocal.get())
    }

    @Test
    fun `signature requested - the parties are e-mailed, in its tenant`() {
        doAnswer {
            tenantId = TenantContext.get()
            2
        }.whenever(service).sendSignatureRequestEmails("c-1")

        listener.onSignatureRequested(ContractSignatureRequestedEvent(contractId = "c-1", tenantId = 7L))

        verify(service).sendSignatureRequestEmails("c-1")
        assertEquals(7L, tenantId)
        assertThreadCleaned()
    }

    @Test
    fun `signature requested - a failure is only logged`() {
        doThrow(IllegalStateException("boom")).whenever(service).sendSignatureRequestEmails("c-1")

        listener.onSignatureRequested(ContractSignatureRequestedEvent(contractId = "c-1", tenantId = 7L))

        assertThreadCleaned()
    }

    @Test
    fun `signed - the signed PDF is generated, in its tenant`() {
        doAnswer {
            tenantId = TenantContext.get()
            "https://s.com/c-1.pdf"
        }.whenever(signedContractService).generate("c-1")

        listener.onSigned(ContractSignedEvent(contractId = "c-1", tenantId = 7L))

        verify(signedContractService).generate("c-1")
        assertEquals(7L, tenantId)
        assertThreadCleaned()
    }

    @Test
    fun `signed - a failure is only logged`() {
        doThrow(IllegalStateException("boom")).whenever(signedContractService).generate("c-1")

        listener.onSigned(ContractSignedEvent(contractId = "c-1", tenantId = 7L))

        assertThreadCleaned()
    }

    private val renewedAt = Date.from(Instant.parse("2026-11-29T00:00:00Z"))
    private val validUntil = Date.from(Instant.parse("2027-05-29T00:00:00Z"))

    @Test
    fun `AC7 - renewed - the parties are e-mailed, in its tenant`() {
        doAnswer {
            tenantId = TenantContext.get()
            2
        }.whenever(service).sendRenewalEmails("c-1", renewedAt, validUntil)

        listener.onRenewed(ContractRenewedEvent(contractId = "c-1", tenantId = 7L, renewedAt = renewedAt, validUntil = validUntil))

        verify(service).sendRenewalEmails("c-1", renewedAt, validUntil)
        assertEquals(7L, tenantId)
        assertThreadCleaned()
    }

    @Test
    fun `AC7 - renewed - a failure is only logged`() {
        doThrow(IllegalStateException("boom")).whenever(service).sendRenewalEmails("c-1", renewedAt, validUntil)

        listener.onRenewed(ContractRenewedEvent(contractId = "c-1", tenantId = 7L, renewedAt = renewedAt, validUntil = validUntil))

        assertThreadCleaned()
    }

    @Test
    fun `AC4 - renewal stopped - the other side is e-mailed, in its tenant`() {
        doAnswer {
            tenantId = TenantContext.get()
            1
        }.whenever(service).sendRenewalStoppedEmails("c-1", "cp-1")

        listener.onRenewalStopped(ContractRenewalStoppedEvent("c-1", 7L, "cp-1"))

        verify(service).sendRenewalStoppedEmails("c-1", "cp-1")
        assertEquals(7L, tenantId)
        assertThreadCleaned()
    }

    @Test
    fun `AC4 - renewal stopped - a failure is only logged`() {
        doThrow(IllegalStateException("boom")).whenever(service).sendRenewalStoppedEmails("c-1", "cp-1")

        listener.onRenewalStopped(ContractRenewalStoppedEvent("c-1", 7L, "cp-1"))

        assertThreadCleaned()
    }

    @Test
    fun `AC5 - renewal reminder - the parties are e-mailed, in its tenant`() {
        doAnswer {
            tenantId = TenantContext.get()
            2
        }.whenever(service).sendRenewalReminderEmails("c-1", validUntil)

        listener.onRenewalReminder(ContractRenewalReminderEvent("c-1", 7L, validUntil))

        verify(service).sendRenewalReminderEmails("c-1", validUntil)
        assertEquals(7L, tenantId)
        assertThreadCleaned()
    }

    @Test
    fun `AC5 - renewal reminder - a failure is only logged`() {
        doThrow(IllegalStateException("boom")).whenever(service).sendRenewalReminderEmails("c-1", validUntil)

        listener.onRenewalReminder(ContractRenewalReminderEvent("c-1", 7L, validUntil))

        assertThreadCleaned()
    }
}

package com.wutsi.ndopify.security.server.event

import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.platform.logger.KVLoggerThreadLocal
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.security.server.service.OtpService
import org.springframework.mail.MailSendException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertNull

class OtpEventListenerTest {
    private val service = mock<OtpService>()
    private val listener = OtpEventListener(service)

    @AfterTest
    fun tearDown() {
        TenantContext.remove()
        KVLoggerThreadLocal.remove()
    }

    @Test
    fun `AC5 - a Mailpit failure is logged, never rethrown, and the tenant is cleared`() {
        doThrow(MailSendException("Mailpit rejected the e-mail: HTTP 500")).whenever(service).sendEmail(1L, "123456")

        listener.onOtpCreated(OtpCreatedEvent(authFactorId = 1L, code = "123456", tenantId = 7L))

        verify(service).sendEmail(1L, "123456")
        assertNull(TenantContext.get())
        assertNull(KVLoggerThreadLocal.get())
    }
}

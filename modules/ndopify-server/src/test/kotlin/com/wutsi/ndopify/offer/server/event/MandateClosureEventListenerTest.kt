package com.wutsi.ndopify.offer.server.event

import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.mandate.server.event.MandateClosedEvent
import com.wutsi.ndopify.offer.server.service.MandateClosureMailService
import com.wutsi.ndopify.platform.logger.KVLoggerThreadLocal
import com.wutsi.ndopify.platform.tenant.TenantContext
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MandateClosureEventListenerTest {
    private val service = mock<MandateClosureMailService>()
    private val listener = MandateClosureEventListener(service)

    @AfterTest
    fun tearDown() {
        TenantContext.remove()
        KVLoggerThreadLocal.remove()
    }

    @Test
    fun `the closing commits - the closure e-mail is sent in the mandate tenant and the thread is cleaned`() {
        var tenantId: Long? = null
        doAnswer {
            tenantId = TenantContext.get()
            true
        }.whenever(service).send(10L)

        listener.onMandateClosed(MandateClosedEvent(mandateId = 10L, tenantId = 7L))

        verify(service).send(10L)
        assertEquals(7L, tenantId)
        assertTrue(TenantContext.get() == null)
        assertNull(KVLoggerThreadLocal.get())
    }

    @Test
    fun `AC5 - a failing send is logged, never rethrown, and the thread is cleaned`() {
        doThrow(RuntimeException("boom")).whenever(service).send(10L)

        listener.onMandateClosed(MandateClosedEvent(mandateId = 10L, tenantId = 7L))

        assertNull(TenantContext.get())
        assertNull(KVLoggerThreadLocal.get())
    }
}

package com.wutsi.ndopify.agent.server.event

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.platform.tenant.TenantContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AgentTelegramLinkEventListenerTest {
    private val service = mock<AgentService>()
    private val listener = AgentTelegramLinkEventListener(service)

    @Test
    fun `the email is sent with the event's tenant and the context is cleared`() {
        var tenantDuringCall: Long? = null
        doAnswer {
            tenantDuringCall = TenantContext.get()
            null
        }.whenever(service).sendTelegramLink(any(), any(), any())

        listener.onAgentTelegramLinkCreated(AgentTelegramLinkCreatedEvent(2L, 10L, "T", 15))

        verify(service).sendTelegramLink(10L, "T", 15)
        assertEquals(2L, tenantDuringCall)
        assertNull(TenantContext.get())
    }

    @Test
    fun `a failure is logged, not thrown`() {
        doThrow(IllegalStateException("down")).whenever(service).sendTelegramLink(any(), any(), any())

        listener.onAgentTelegramLinkCreated(AgentTelegramLinkCreatedEvent(2L, 10L, "T", 15))

        assertNull(TenantContext.get())
    }
}

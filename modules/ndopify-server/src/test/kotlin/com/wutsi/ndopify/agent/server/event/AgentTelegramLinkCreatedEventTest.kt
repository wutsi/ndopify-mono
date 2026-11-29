package com.wutsi.ndopify.agent.server.event

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AgentTelegramLinkCreatedEventTest {
    @Test
    fun `toString masks the token`() {
        val event = AgentTelegramLinkCreatedEvent(tenantId = 2L, agentId = 10L, token = "T", ttlMinutes = 15)

        val text = event.toString()
        assertTrue(text.contains("agentId=10"))
        assertFalse(text.contains("token=T"), "the clear token must never be logged")
        assertFalse(text.contains(" T,"), "the clear token must never be logged")
    }
}

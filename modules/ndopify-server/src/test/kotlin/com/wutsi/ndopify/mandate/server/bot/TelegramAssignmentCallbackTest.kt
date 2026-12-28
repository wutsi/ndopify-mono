package com.wutsi.ndopify.mandate.server.bot

import com.wutsi.ndopify.mandate.server.bot.TelegramAssignmentCallback.Action
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TelegramAssignmentCallbackTest {
    @Test
    fun `AC3 - a button on a message sent before the deployment still works`() {
        assertEquals(TelegramAssignmentCallback.Call(Action.ACCEPT, 9L), TelegramAssignmentCallback.parse("accept:9"))
        assertEquals(TelegramAssignmentCallback.Call(Action.DECLINE, 9L), TelegramAssignmentCallback.parse("decline:9"))
        assertEquals("accept:9", TelegramAssignmentCallback.data(Action.ACCEPT, 9L))
        assertEquals("decline:9", TelegramAssignmentCallback.data(Action.DECLINE, 9L))
    }

    @Test
    fun `anything else is not a call`() {
        assertNull(TelegramAssignmentCallback.parse(null))
        assertNull(TelegramAssignmentCallback.parse(""))
        assertNull(TelegramAssignmentCallback.parse("accept"))
        assertNull(TelegramAssignmentCallback.parse("accept:"))
        assertNull(TelegramAssignmentCallback.parse("accept:abc"))
        assertNull(TelegramAssignmentCallback.parse("open:9"))
        assertNull(TelegramAssignmentCallback.parse("accept:9:extra"))
    }
}

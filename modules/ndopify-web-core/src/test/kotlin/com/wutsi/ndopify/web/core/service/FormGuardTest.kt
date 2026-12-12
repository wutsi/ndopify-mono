package com.wutsi.ndopify.web.core.service

import org.springframework.mock.web.MockHttpSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FormGuardTest {
    @Test
    fun `a filled honeypot is a suspected bot`() {
        assertTrue(FormGuard.isHoneypotFilled("spam"))
        assertFalse(FormGuard.isHoneypotFilled("  "))
        assertFalse(FormGuard.isHoneypotFilled(null))
    }

    @Test
    fun `a submission under the minimum fill time is too fast`() {
        val now = 1_800_000_000_000L
        assertTrue(FormGuard.isTooFast(now - 2_999, now))
        assertFalse(FormGuard.isTooFast(now - FormGuard.MIN_FILL_MILLIS, now))
    }

    @Test
    fun `an unknown start is not evidence`() {
        assertFalse(FormGuard.isTooFast(0, 1_800_000_000_000L))
    }

    @Test
    fun `the start is the first mark only`() {
        val session = MockHttpSession()
        FormGuard.markStart(session, "form", 1_000)
        FormGuard.markStart(session, "form", 2_000)
        assertEquals(1_000, FormGuard.startOf(session, "form"))
        assertEquals(0, FormGuard.startOf(MockHttpSession(), "form"))
    }
}

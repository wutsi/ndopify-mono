package com.wutsi.ndopify.security.server.service

import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.wutsi.ndopify.platform.logger.DefaultKVLogger
import com.wutsi.ndopify.platform.logger.LoggerEncoder
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.slf4j.Logger
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class QaSignInLogTest {
    private val slf4j = mock<Logger>()
    private val log = QaSignInLog(DefaultKVLogger(slf4j, LoggerEncoder()))

    // The sentinels the line must never carry; QaSignInLog has no parameter that could receive them
    private val secret = "qa-sign-in-secret"
    private val token = "eyJhbGciOiJIUzI1NiJ9.payload.signature"

    @AfterTest
    fun tearDown() = TenantContext.remove()

    @Test
    fun `AC6 - success names the persona, account and tenant, never the token or secret`() {
        TenantContext.set(1)

        log.success("busy-agent", 7)

        val line = capture()
        assertEquals("qa_sign_in_outcome=success qa_sign_in_persona=busy-agent tenant_id=1 user_id=7", line)
        assertFalse(line.contains(secret))
        assertFalse(line.contains(token))
    }

    @Test
    fun `AC6 - denial names the reason and a fixed persona only, never an unknown input`() {
        TenantContext.set(1)

        log.denied(QaSignInLog.REASON_UNKNOWN_PERSONA)

        assertEquals("qa_sign_in_outcome=denied qa_sign_in_reason=unknown_persona tenant_id=1", capture())
    }

    @Test
    fun `AC6 - a denial names the fixed persona and the account when known`() {
        TenantContext.set(1)

        log.denied(QaSignInLog.REASON_ACCESS_DENIED, "busy-agent", userId = 7)

        val line = capture()
        assertEquals(
            "qa_sign_in_outcome=denied qa_sign_in_persona=busy-agent qa_sign_in_reason=access_denied " +
                "tenant_id=1 user_id=7",
            line,
        )
        assertFalse(line.contains(secret))
        assertFalse(line.contains(token))
    }

    @Test
    fun `AC6 - invalid secret keeps the fixed persona and no account`() {
        TenantContext.set(2)

        log.denied(QaSignInLog.REASON_INVALID_SECRET, "busy-agent")

        assertEquals(
            "qa_sign_in_outcome=denied qa_sign_in_persona=busy-agent qa_sign_in_reason=invalid_secret tenant_id=2",
            capture(),
        )
    }

    private fun capture(): String {
        val captor = argumentCaptor<String>()
        verify(slf4j).info(captor.capture())
        return captor.firstValue
    }
}

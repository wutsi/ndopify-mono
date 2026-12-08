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

class ApiKeyLogTest {
    private val slf4j = mock<Logger>()
    private val log = ApiKeyLog(DefaultKVLogger(slf4j, LoggerEncoder()))

    // The sentinels the line must never carry; ApiKeyLog has no parameter that could receive them
    private val secret = "A".repeat(43)
    private val password = "p@ss"

    @AfterTest
    fun tearDown() = TenantContext.remove()

    @Test
    fun `denied - names the action, reason, ids and tenant, never the secret or the password`() {
        TenantContext.set(1)

        log.denied(ApiKeyLog.EXCHANGE, ApiKeyLog.REASON_REVOKED, apiKeyId = 5, userId = 11)

        val line = capture()
        assertEquals(
            "api_key_action=exchange api_key_id=5 api_key_outcome=denied api_key_reason=revoked tenant_id=1 user_id=11",
            line,
        )
        assertFalse(line.contains(secret))
        assertFalse(line.contains(password))
    }

    @Test
    fun `success - the ids are left out when unknown`() {
        TenantContext.set(2)

        log.success(ApiKeyLog.MINT)

        assertEquals("api_key_action=mint api_key_outcome=success tenant_id=2", capture())
    }

    @Test
    fun `read - the entity, filters, count, ids and tenant, never content`() {
        TenantContext.set(1)

        log.read(
            entity = "mandates",
            filters = linkedMapOf("status" to listOf("APPROVED"), "limit" to listOf("5")),
            resultCount = 2,
            apiKeyId = 1,
            userId = 11,
        )

        assertEquals(
            "api_key_action=read api_key_id=1 api_key_outcome=success entity=mandates filter_limit=5 " +
                "filter_status=APPROVED result_count=2 tenant_id=1 user_id=11",
            capture(),
        )
    }

    @Test
    fun `read denial - the reason is the rule`() {
        TenantContext.set(1)

        log.read("kyc", emptyMap(), 0, apiKeyId = 1, userId = 11, reason = ApiKeyLog.REASON_READ_EXCLUDED)

        assertEquals(
            "api_key_action=read api_key_id=1 api_key_outcome=denied api_key_reason=read_excluded entity=kyc " +
                "result_count=0 tenant_id=1 user_id=11",
            capture(),
        )
    }

    private fun capture(): String {
        val captor = argumentCaptor<String>()
        verify(slf4j).info(captor.capture())
        return captor.firstValue
    }
}

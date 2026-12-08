package com.wutsi.ndopify.security.server.endpoint

import com.nhaarman.mockitokotlin2.verify
import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.security.dto.AuthenticateResponse
import com.wutsi.ndopify.security.dto.ExchangeApiKeyRequest
import com.wutsi.ndopify.security.dto.WhoAmIResponse
import com.wutsi.ndopify.security.server.dao.ApiKeyRepository
import com.wutsi.ndopify.security.server.service.ApiKeyLog
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals

@Sql(value = ["/db/test/clean.sql", "/db/test/security/ApiKeyEndpoint.sql"])
class WhoAmIEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired private lateinit var repository: ApiKeyRepository

    @MockitoBean private lateinit var log: ApiKeyLog

    @Test
    fun `me - the key's user, tenant, scope and expiry`() {
        val token = exchange()

        val response = `as`(token) { rest.getForEntity("/v1/api-keys/me", WhoAmIResponse::class.java) }

        assertEquals(HttpStatus.OK, response.statusCode)
        val body = response.body!!
        assertEquals(11L, body.userId)
        assertEquals("admin@example.com", body.email)
        assertEquals(1L, body.tenantId)
        assertEquals("Ndopify", body.tenantName)
        assertEquals("read-only", body.scope)
        assertEquals(repository.findById(1L).get().expiresAt.time, body.expiresAt.time)
        verify(log).success(ApiKeyLog.WHOAMI, apiKeyId = 1L, userId = 11L)
    }

    @Test
    fun `me - a normal admin token is refused`() {
        val response = asAdmin { rest.getForEntity("/v1/api-keys/me", ErrorResponse::class.java) }

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.API_KEY_SESSION_REQUIRED, response.body?.error?.code)
        verify(log).denied(ApiKeyLog.WHOAMI, ApiKeyLog.REASON_SESSION_REQUIRED, userId = 11L)
    }

    private fun exchange(): String =
        rest.postForEntity(
            "/v1/api-keys/exchange",
            ExchangeApiKeyRequest(apiKey = "ndk_1.${"A".repeat(43)}"),
            AuthenticateResponse::class.java,
        ).body!!.accessToken
}

package com.wutsi.ndopify.security.server.endpoint

import com.nhaarman.mockitokotlin2.verify
import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.RoleCode
import com.wutsi.ndopify.security.dto.ApiKeyScope
import com.wutsi.ndopify.security.dto.ApiKeyState
import com.wutsi.ndopify.security.dto.CreateApiKeyRequest
import com.wutsi.ndopify.security.dto.CreateApiKeyResponse
import com.wutsi.ndopify.security.server.dao.ApiKeyRepository
import com.wutsi.ndopify.security.server.service.ApiKeyLog
import com.wutsi.ndopify.security.server.service.ApiKeySecret
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.jdbc.Sql
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/security/ApiKeyEndpoint.sql"])
class CreateApiKeyEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired private lateinit var repository: ApiKeyRepository

    @MockitoBean private lateinit var log: ApiKeyLog

    @Test
    fun create() {
        val response = asAdmin {
            rest.postForEntity(
                "/v1/api-keys",
                CreateApiKeyRequest(label = "laptop", scope = ApiKeyScope.READ_ONLY),
                CreateApiKeyResponse::class.java,
            )
        }

        assertEquals(HttpStatus.OK, response.statusCode)
        val body = response.body!!
        assertEquals("laptop", body.key.label)
        assertEquals(1L, body.key.tenantId)
        assertEquals("Ndopify", body.key.tenantName)
        assertEquals(ApiKeyScope.READ_ONLY, body.key.scope)
        assertEquals(ApiKeyState.ACTIVE, body.key.state)
        val days = Duration.between(Instant.now(), body.key.expiresAt.toInstant()).toDays()
        assertTrue(days in 89L..90L)
        assertTrue(body.apiKey.matches(Regex("""ndk_1\.[A-Za-z0-9_-]{43}""")))

        val stored = repository.findBySecretHash(ApiKeySecret.hash(body.apiKey.substringAfter('.')))!!
        assertEquals(body.key.id, stored.id)
        assertNotEquals(body.apiKey, stored.secretHash)
        assertFalse(stored.secretHash.contains(body.apiKey.substringAfter('.')))

        // The only trace of the mint: its id and the caller, never the secret
        verify(log).success(ApiKeyLog.MINT, apiKeyId = body.key.id, userId = 11L)
    }

    @Test
    fun `a scope other than read-only is refused`() {
        val response = asAdmin {
            rest.postForEntity(
                "/v1/api-keys",
                CreateApiKeyRequest(label = "laptop", scope = "write"),
                ErrorResponse::class.java,
            )
        }

        assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
        assertEquals(ErrorCode.API_KEY_SCOPE_INVALID, response.body?.error?.code)
        verify(log).denied(ApiKeyLog.MINT, ApiKeyLog.REASON_SCOPE_INVALID, userId = 11L)
    }

    @Test
    fun `a support role cannot mint`() {
        val token = createAccessToken(roles = arrayOf(RoleCode.SUPPORT))
        val response = `as`(token) {
            rest.postForEntity(
                "/v1/api-keys",
                CreateApiKeyRequest(label = "laptop", scope = ApiKeyScope.READ_ONLY),
                ErrorResponse::class.java,
            )
        }

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.AUTH_ACCESS_DENIED, response.body?.error?.code)
        verify(log).denied(ApiKeyLog.MINT, ApiKeyLog.REASON_NOT_ADMIN, userId = 11L)
    }
}

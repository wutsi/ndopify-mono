package com.wutsi.ndopify.security.server.endpoint

import com.auth0.jwt.JWT
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.refdata.dto.RoleCode
import com.wutsi.ndopify.security.dto.ApiKey
import com.wutsi.ndopify.security.dto.ApiKeyScope
import com.wutsi.ndopify.security.dto.AuthenticateResponse
import com.wutsi.ndopify.security.dto.CreateApiKeyRequest
import com.wutsi.ndopify.security.dto.CreateApiKeyResponse
import com.wutsi.ndopify.security.dto.ExchangeApiKeyRequest
import com.wutsi.ndopify.security.server.service.AccessTokenService
import com.wutsi.ndopify.security.server.service.ApiKeyLog
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.jdbc.Sql
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Sql(value = ["/db/test/clean.sql", "/db/test/security/ApiKeyEndpoint.sql"])
class ExchangeApiKeyEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired private lateinit var tokenService: AccessTokenService

    @MockitoBean private lateinit var log: ApiKeyLog
    private val liveKey = "ndk_1.${"A".repeat(43)}"

    @Test
    fun exchange() {
        val response = rest.postForEntity(
            "/v1/api-keys/exchange",
            ExchangeApiKeyRequest(apiKey = liveKey),
            AuthenticateResponse::class.java,
        )

        assertEquals(HttpStatus.OK, response.statusCode)
        val principal = tokenService.decode(response.body!!.accessToken)
        assertEquals(11L, principal.getUserId())
        assertEquals(1L, principal.getTenantId())
        assertEquals(ApplicationCode.ADMIN_CONSOLE, principal.getApplication())
        assertEquals(listOf(RoleCode.ADMIN), principal.getRoles().toList())
        assertEquals("read-only", principal.getScope())
        assertEquals(1L, principal.getApiKeyId())
        assertFalse(response.body!!.accessToken.contains(liveKey))

        val jwt = JWT.decode(response.body!!.accessToken)
        assertEquals(3600L, Duration.between(jwt.issuedAtAsInstant, jwt.expiresAtAsInstant).seconds)
        assertTrue(jwt.getClaim(AccessTokenService.CLAIM_NON_RENEWABLE).asBoolean())

        verify(log).success(ApiKeyLog.EXCHANGE, apiKeyId = 1L, userId = 11L)
    }

    @Test
    fun `an expired, revoked, unknown or malformed key is refused`() {
        assertRefused("ndk_1.${"E".repeat(43)}", HttpStatus.UNAUTHORIZED, ErrorCode.API_KEY_EXPIRED)
        verify(log).denied(ApiKeyLog.EXCHANGE, ApiKeyLog.REASON_EXPIRED, apiKeyId = 4L, userId = 11L)

        assertRefused("ndk_1.${"R".repeat(43)}", HttpStatus.UNAUTHORIZED, ErrorCode.API_KEY_REVOKED)
        verify(log).denied(ApiKeyLog.EXCHANGE, ApiKeyLog.REASON_REVOKED, apiKeyId = 5L, userId = 11L)

        assertRefused("ndk_1.${"Z".repeat(43)}", HttpStatus.UNAUTHORIZED, ErrorCode.API_KEY_INVALID)
        assertRefused("not-a-key", HttpStatus.UNAUTHORIZED, ErrorCode.API_KEY_INVALID)
        // An unknown or malformed key has no id and no user to log
        verify(log, times(2)).denied(ApiKeyLog.EXCHANGE, ApiKeyLog.REASON_UNKNOWN)
    }

    @Test
    fun `a key of another tenant is a tenant mismatch`() {
        assertRefused("ndk_2.${"T".repeat(43)}", HttpStatus.FORBIDDEN, ErrorCode.API_KEY_TENANT_MISMATCH)
        // Refused before the lookup: no key id, no user
        verify(log).denied(ApiKeyLog.EXCHANGE, ApiKeyLog.REASON_TENANT_MISMATCH)
    }

    @Test
    fun `a user no longer a member, or no longer an admin, is refused`() {
        assertRefused("ndk_1.${"N".repeat(43)}", HttpStatus.FORBIDDEN, ErrorCode.API_KEY_USER_INVALID)
        verify(log).denied(ApiKeyLog.EXCHANGE, ApiKeyLog.REASON_USER_INVALID, apiKeyId = 7L, userId = 15L)

        assertRefused("ndk_1.${"S".repeat(43)}", HttpStatus.FORBIDDEN, ErrorCode.API_KEY_USER_NOT_ADMIN)
        verify(log).denied(ApiKeyLog.EXCHANGE, ApiKeyLog.REASON_USER_NOT_ADMIN, apiKeyId = 6L, userId = 14L)
    }

    @Test
    fun `rotation - a new key works and the old one fails revoked`() {
        val created = asAdmin {
            rest.postForEntity(
                "/v1/api-keys",
                CreateApiKeyRequest(label = "rotated", scope = ApiKeyScope.READ_ONLY),
                CreateApiKeyResponse::class.java,
            )
        }.body!!

        asAdmin { rest.postForEntity("/v1/api-keys/1/revoke", null, ApiKey::class.java) }

        val old = rest.postForEntity(
            "/v1/api-keys/exchange",
            ExchangeApiKeyRequest(apiKey = liveKey),
            ErrorResponse::class.java,
        )
        assertEquals(HttpStatus.UNAUTHORIZED, old.statusCode)
        assertEquals(ErrorCode.API_KEY_REVOKED, old.body?.error?.code)

        val fresh = rest.postForEntity(
            "/v1/api-keys/exchange",
            ExchangeApiKeyRequest(apiKey = created.apiKey),
            AuthenticateResponse::class.java,
        )
        assertEquals(HttpStatus.OK, fresh.statusCode)
        val principal = tokenService.decode(fresh.body!!.accessToken)
        assertEquals(11L, principal.getUserId())
        assertEquals(created.key.id, principal.getApiKeyId())

        verify(log).success(ApiKeyLog.MINT, apiKeyId = created.key.id, userId = 11L)
        verify(log).success(ApiKeyLog.REVOKE, apiKeyId = 1L, userId = 11L)
        verify(log).denied(ApiKeyLog.EXCHANGE, ApiKeyLog.REASON_REVOKED, apiKeyId = 1L, userId = 11L)
        verify(log).success(ApiKeyLog.EXCHANGE, apiKeyId = created.key.id, userId = 11L)
    }

    private fun assertRefused(key: String, status: HttpStatus, code: String) {
        val response = rest.postForEntity(
            "/v1/api-keys/exchange",
            ExchangeApiKeyRequest(apiKey = key),
            ErrorResponse::class.java,
        )
        assertEquals(status, response.statusCode)
        assertEquals(code, response.body?.error?.code)
        assertFalse(response.body.toString().contains(key.substringAfter('.')))
    }
}

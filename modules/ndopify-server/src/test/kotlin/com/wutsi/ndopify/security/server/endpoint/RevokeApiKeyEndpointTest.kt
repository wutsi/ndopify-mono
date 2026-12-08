package com.wutsi.ndopify.security.server.endpoint

import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.RoleCode
import com.wutsi.ndopify.security.dto.ApiKey
import com.wutsi.ndopify.security.dto.ApiKeyState
import com.wutsi.ndopify.security.server.dao.ApiKeyRepository
import com.wutsi.ndopify.security.server.service.ApiKeyLog
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@Sql(value = ["/db/test/clean.sql", "/db/test/security/ApiKeyEndpoint.sql"])
class RevokeApiKeyEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired private lateinit var repository: ApiKeyRepository

    @MockitoBean private lateinit var log: ApiKeyLog

    @Test
    fun `revoke - is immediate and idempotent`() {
        val first = asAdmin { rest.postForEntity("/v1/api-keys/1/revoke", null, ApiKey::class.java) }
        assertEquals(HttpStatus.OK, first.statusCode)
        assertEquals(ApiKeyState.REVOKED, first.body!!.state)
        assertNotNull(first.body!!.revokedAt)
        assertNotNull(repository.findById(1L).get().revokedAt)

        val second = asAdmin { rest.postForEntity("/v1/api-keys/1/revoke", null, ApiKey::class.java) }
        assertEquals(HttpStatus.OK, second.statusCode)
        assertEquals(ApiKeyState.REVOKED, second.body!!.state)
        verify(log, times(2)).success(ApiKeyLog.REVOKE, apiKeyId = 1L, userId = 11L)
    }

    @Test
    fun `revoke - another admin's key, another tenant's key and an unknown id are not found`() {
        val otherAdmin = asAdmin {
            rest.postForEntity("/v1/api-keys/2/revoke", null, ErrorResponse::class.java)
        }
        assertEquals(HttpStatus.NOT_FOUND, otherAdmin.statusCode)
        assertEquals(ErrorCode.API_KEY_NOT_FOUND, otherAdmin.body?.error?.code)
        verify(log).denied(ApiKeyLog.REVOKE, ApiKeyLog.REASON_NOT_FOUND, apiKeyId = 2L, userId = 11L)

        val otherTenant = asAdmin {
            rest.postForEntity("/v1/api-keys/3/revoke", null, ErrorResponse::class.java)
        }
        assertEquals(HttpStatus.NOT_FOUND, otherTenant.statusCode)
        assertEquals(ErrorCode.API_KEY_NOT_FOUND, otherTenant.body?.error?.code)

        val unknown = asAdmin {
            rest.postForEntity("/v1/api-keys/999/revoke", null, ErrorResponse::class.java)
        }
        assertEquals(HttpStatus.NOT_FOUND, unknown.statusCode)
        assertEquals(ErrorCode.API_KEY_NOT_FOUND, unknown.body?.error?.code)

        assertNull(repository.findById(2L).get().revokedAt)
    }

    @Test
    fun `revoke - a support role cannot revoke`() {
        val token = createAccessToken(roles = arrayOf(RoleCode.SUPPORT))
        val response = `as`(token) {
            rest.postForEntity("/v1/api-keys/1/revoke", null, ErrorResponse::class.java)
        }

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.AUTH_ACCESS_DENIED, response.body?.error?.code)
        verify(log).denied(ApiKeyLog.REVOKE, ApiKeyLog.REASON_NOT_ADMIN, userId = 11L)
    }
}

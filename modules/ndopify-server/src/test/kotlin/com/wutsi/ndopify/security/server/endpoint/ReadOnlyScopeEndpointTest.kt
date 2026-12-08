package com.wutsi.ndopify.security.server.endpoint

import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.refdata.dto.RoleCode
import com.wutsi.ndopify.security.dto.ApiKeyScope
import com.wutsi.ndopify.security.dto.CreateApiKeyRequest
import com.wutsi.ndopify.security.server.service.AccessTokenService
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

@Sql(value = ["/db/test/clean.sql", "/db/test/security/ApiKeyEndpoint.sql"])
class ReadOnlyScopeEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired private lateinit var tokenService: AccessTokenService

    private fun readOnlyToken() = tokenService.create(
        application = ApplicationCode.ADMIN_CONSOLE,
        userId = USER_ID,
        roles = arrayOf(RoleCode.ADMIN),
        tenantId = TENANT_ID,
        scope = ApiKeyScope.READ_ONLY,
        apiKeyId = 1L,
        nonRenewable = true,
    )

    @Test
    fun `a key session cannot write`() {
        val response = `as`(readOnlyToken()) {
            rest.postForEntity(
                "/v1/api-keys",
                CreateApiKeyRequest(label = "another", scope = ApiKeyScope.READ_ONLY),
                ErrorResponse::class.java,
            )
        }

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.API_KEY_READ_ONLY, response.body?.error?.code)
    }

    @Test
    fun `a key session cannot refresh`() {
        val response = `as`(readOnlyToken()) {
            rest.postForEntity("/v1/auth/refresh", null, ErrorResponse::class.java)
        }

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.API_KEY_READ_ONLY, response.body?.error?.code)
    }

    @Test
    fun `a key session can read`() {
        val response = `as`(readOnlyToken()) {
            rest.getForEntity("/v1/api-keys/me", String::class.java)
        }

        assertEquals(HttpStatus.OK, response.statusCode)
    }

    @Test
    fun `a normal admin token is not the read-only scope`() {
        val response = asAdmin {
            rest.postForEntity(
                "/v1/api-keys",
                CreateApiKeyRequest(label = "another", scope = ApiKeyScope.READ_ONLY),
                String::class.java,
            )
        }

        assertNotEquals(HttpStatus.FORBIDDEN, response.statusCode)
    }
}

package com.wutsi.ndopify.security.server.endpoint

import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.anyOrNull
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.mandate.dto.GetMandateResponse
import com.wutsi.ndopify.mandate.dto.SearchMandateResponse
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.refdata.dto.RoleCode
import com.wutsi.ndopify.security.dto.ApiKeyScope
import com.wutsi.ndopify.security.dto.CreateApiKeyRequest
import com.wutsi.ndopify.security.server.service.AccessTokenService
import com.wutsi.ndopify.security.server.service.ApiKeyLog
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals

@Sql(value = ["/db/test/clean.sql", "/db/test/mandate/SearchMandateEndpoint.sql"])
class OperatorReadEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @Autowired
    private lateinit var tokenService: AccessTokenService

    @MockitoBean
    private lateinit var log: ApiKeyLog

    private fun keyToken(tenantId: Long = TENANT_ID) = tokenService.create(
        application = ApplicationCode.ADMIN_CONSOLE,
        userId = USER_ID,
        roles = arrayOf(RoleCode.ADMIN),
        tenantId = tenantId,
        nonRenewable = true,
        scope = ApiKeyScope.READ_ONLY,
        apiKeyId = 1L,
    )

    @Test
    fun `a key session searches with filters and the read is logged`() {
        val response = `as`(keyToken()) {
            rest.getForEntity("/v1/mandates?status=APPROVED&limit=5&offset=0", SearchMandateResponse::class.java)
        }

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(listOf(3L), response.body!!.mandates.map { it.id })
        verify(log).read(
            "mandates",
            linkedMapOf("status" to listOf("APPROVED"), "limit" to listOf("5"), "offset" to listOf("0")),
            response.body!!.mandates.size,
            apiKeyId = 1L,
            userId = USER_ID,
        )
    }

    @Test
    fun `a key session gets a record and one row is logged`() {
        val response = `as`(keyToken()) {
            rest.getForEntity("/v1/mandates/1", GetMandateResponse::class.java)
        }

        assertEquals(HttpStatus.OK, response.statusCode)
        verify(log).read("mandates", emptyMap(), 1, apiKeyId = 1L, userId = USER_ID)
    }

    @Test
    fun `a key session reads nothing of another tenant`() {
        val response = `as`(keyToken()) { rest.getForEntity("/v1/mandates/4", ErrorResponse::class.java) }

        assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
        assertEquals(ErrorCode.MANDATE_NOT_FOUND, response.body?.error?.code)
        verify(log).read(
            "mandates", emptyMap(), 0, apiKeyId = 1L, userId = USER_ID,
            reason = ErrorCode.MANDATE_NOT_FOUND,
        )
    }

    @Test
    fun `a key session cannot reach an excluded read`() {
        val response = `as`(keyToken()) { rest.getForEntity("/v1/payment-methods", ErrorResponse::class.java) }

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.API_KEY_READ_EXCLUDED, response.body?.error?.code)
        verify(log).read(
            "payment-methods", emptyMap(), 0, apiKeyId = 1L, userId = USER_ID,
            reason = ApiKeyLog.REASON_READ_EXCLUDED,
        )
    }

    @Test
    fun `a normal admin read is not the operator line`() {
        asAdmin { rest.getForEntity("/v1/mandates?limit=5&offset=0", SearchMandateResponse::class.java) }
        verify(log, never()).read(any(), any(), any(), anyOrNull(), anyOrNull(), anyOrNull())
    }

    @Test
    fun `the key session still cannot write`() {
        val response = `as`(keyToken()) {
            rest.postForEntity(
                "/v1/api-keys",
                CreateApiKeyRequest("x", ApiKeyScope.READ_ONLY),
                ErrorResponse::class.java,
            )
        }

        assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
        assertEquals(ErrorCode.API_KEY_READ_ONLY, response.body?.error?.code)
    }
}

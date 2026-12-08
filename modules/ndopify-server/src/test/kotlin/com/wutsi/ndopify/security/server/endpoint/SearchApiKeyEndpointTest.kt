package com.wutsi.ndopify.security.server.endpoint

import com.nhaarman.mockitokotlin2.verify
import com.wutsi.ndopify.AuthorizationAwareEndpointIntegrationTest
import com.wutsi.ndopify.security.dto.ApiKeyState
import com.wutsi.ndopify.security.dto.SearchApiKeyResponse
import com.wutsi.ndopify.security.server.service.ApiKeyLog
import org.springframework.http.HttpStatus
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.jdbc.Sql
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

@Sql(value = ["/db/test/clean.sql", "/db/test/security/ApiKeyEndpoint.sql"])
class SearchApiKeyEndpointTest : AuthorizationAwareEndpointIntegrationTest() {
    @MockitoBean private lateinit var log: ApiKeyLog

    @Test
    fun `list - the caller's own keys only, with their computed state`() {
        val response = asAdmin {
            rest.getForEntity("/v1/api-keys", SearchApiKeyResponse::class.java)
        }

        assertEquals(HttpStatus.OK, response.statusCode)
        val keys = response.body!!.apiKeys
        assertEquals(setOf(1L, 4L, 5L), keys.map { it.id }.toSet())
        assertEquals(ApiKeyState.ACTIVE, keys.first { it.id == 1L }.state)
        assertEquals(ApiKeyState.EXPIRED, keys.first { it.id == 4L }.state)
        assertEquals(ApiKeyState.REVOKED, keys.first { it.id == 5L }.state)
        verify(log).success(ApiKeyLog.LIST, userId = 11L)
    }

    @Test
    fun `list - no secret in the body`() {
        val response = asAdmin {
            rest.getForEntity("/v1/api-keys", String::class.java)
        }

        assertFalse(response.body!!.contains("\"apiKey\":"))
        assertFalse(response.body!!.contains("secret"))
    }

    @Test
    fun `list - an admin with no keys gets an empty list`() {
        userId = 16L
        val response = asAdmin {
            rest.getForEntity("/v1/api-keys", SearchApiKeyResponse::class.java)
        }

        assertEquals(HttpStatus.OK, response.statusCode)
        assertEquals(emptyList(), response.body!!.apiKeys)
        verify(log).success(ApiKeyLog.LIST, userId = 16L)
    }
}

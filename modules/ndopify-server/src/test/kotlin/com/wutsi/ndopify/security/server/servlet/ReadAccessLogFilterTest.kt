package com.wutsi.ndopify.security.server.servlet

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.anyOrNull
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.wutsi.ndopify.security.dto.ApiKeyScope
import com.wutsi.ndopify.security.dto.JwtPrincipal
import com.wutsi.ndopify.security.server.service.ApiKeyLog
import jakarta.servlet.http.HttpServletResponse
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ReadAccessLogFilterTest {
    private val log = mock<ApiKeyLog>()
    private val filter = ReadAccessLogFilter(log, jacksonObjectMapper())
    private val key = JwtPrincipal(
        JWT.decode(
            JWT.create()
                .withClaim(JwtPrincipal.CLAIM_USER_ID, 11)
                .withClaim(JwtPrincipal.CLAIM_TENANT_ID, 1)
                .withClaim(JwtPrincipal.CLAIM_SCOPE, ApiKeyScope.READ_ONLY)
                .withClaim(JwtPrincipal.CLAIM_API_KEY_ID, 1)
                .sign(Algorithm.HMAC256("secret")),
        ),
    )
    private val admin = JwtPrincipal(
        JWT.decode(
            JWT.create()
                .withClaim(JwtPrincipal.CLAIM_USER_ID, 11)
                .withClaim(JwtPrincipal.CLAIM_TENANT_ID, 1)
                .sign(Algorithm.HMAC256("secret")),
        ),
    )

    @Test
    fun `a search logs the entity, filters, page and row count`() {
        val request = MockHttpServletRequest("GET", "/v1/mandates")
        request.addParameter("status", "APPROVED")
        request.addParameter("limit", "5")
        request.addParameter("offset", "0")
        val response = MockHttpServletResponse()

        asCaller(key) {
            filter.doFilter(request, response) { _, res ->
                (res as HttpServletResponse).writer.write("""{"mandates":[{},{}]}""")
            }
        }

        verify(log).read(
            "mandates",
            linkedMapOf("status" to listOf("APPROVED"), "limit" to listOf("5"), "offset" to listOf("0")),
            2,
            apiKeyId = 1L,
            userId = 11L,
            reason = null,
        )
        assertEquals("""{"mandates":[{},{}]}""", response.contentAsString)
    }

    @Test
    fun `a get logs one record`() {
        val response = MockHttpServletResponse()
        asCaller(key) {
            filter.doFilter(MockHttpServletRequest("GET", "/v1/mandates/5"), response) { _, res ->
                (res as HttpServletResponse).writer.write("""{"mandate":{}}""")
            }
        }

        verify(log).read("mandates", emptyMap(), 1, apiKeyId = 1L, userId = 11L, reason = null)
        assertEquals("""{"mandate":{}}""", response.contentAsString)
    }

    @Test
    fun `an empty search logs zero`() {
        asCaller(key) {
            filter.doFilter(MockHttpServletRequest("GET", "/v1/mandates"), MockHttpServletResponse()) { _, res ->
                (res as HttpServletResponse).writer.write("""{"mandates":[]}""")
            }
        }

        verify(log).read("mandates", emptyMap(), 0, apiKeyId = 1L, userId = 11L, reason = null)
    }

    @Test
    fun `a denial logs its rule and zero`() {
        val response = MockHttpServletResponse()
        asCaller(key) {
            filter.doFilter(MockHttpServletRequest("GET", "/v1/mandates/9"), response) { _, res ->
                (res as HttpServletResponse).status = 404
                res.writer.write("""{"error":{"code":"urn:wutsi:ndopify:error:mandate:not-found"}}""")
            }
        }

        verify(log).read(
            "mandates", emptyMap(), 0, apiKeyId = 1L, userId = 11L,
            reason = "urn:wutsi:ndopify:error:mandate:not-found",
        )
    }

    @Test
    fun `a throwing chain logs a failure and copies the body`() {
        val failed = assertFailsWith<IllegalStateException> {
            asCaller(key) {
                filter.doFilter(MockHttpServletRequest("GET", "/v1/mandates"), MockHttpServletResponse()) { _, _ ->
                    throw IllegalStateException("boom")
                }
            }
        }
        assertEquals("boom", failed.message)
        verify(log).read("mandates", emptyMap(), 0, apiKeyId = 1L, userId = 11L, reason = "http_500")
    }

    @Test
    fun `a normal admin, a POST and whoami are not logged`() {
        asCaller(admin) {
            filter.doFilter(MockHttpServletRequest("GET", "/v1/mandates"), MockHttpServletResponse()) { _, _ -> }
        }
        asCaller(key) {
            filter.doFilter(MockHttpServletRequest("POST", "/v1/mandates"), MockHttpServletResponse()) { _, _ -> }
            filter.doFilter(MockHttpServletRequest("GET", "/v1/api-keys/me"), MockHttpServletResponse()) { _, _ -> }
        }

        verify(log, never()).read(any(), any(), any(), anyOrNull(), anyOrNull(), anyOrNull())
    }

    private fun asCaller(principal: JwtPrincipal, block: () -> Unit) {
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken(principal, null, emptyList())
        try {
            block()
        } finally {
            SecurityContextHolder.clearContext()
        }
    }
}

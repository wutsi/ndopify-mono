package com.wutsi.ndopify.security.server.servlet

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.anyOrNull
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.clearInvocations
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.ForbiddenException
import com.wutsi.ndopify.security.dto.ApiKeyScope
import com.wutsi.ndopify.security.dto.JwtPrincipal
import com.wutsi.ndopify.security.server.service.ApiKeyLog
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.web.servlet.HandlerExceptionResolver
import org.springframework.web.servlet.ModelAndView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExcludedReadFilterTest {
    private val resolver = mock<HandlerExceptionResolver>()
    private val log = mock<ApiKeyLog>()
    private val filter = ExcludedReadFilter(resolver, log)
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

    init {
        whenever(resolver.resolveException(any(), any(), anyOrNull(), any())).thenReturn(ModelAndView())
    }

    @Test
    fun `every excluded endpoint is refused for a key session`() {
        val paths = listOf(
            "/v1/kyc/cases", "/v1/kyc/cases/1", "/v1/kyc/cases/images/1/url",
            "/v1/identifications", "/v1/identifications/1",
            "/v1/payment-methods", "/v1/payment-methods/1",
            "/v1/mandates/1/documents", "/v1/mandates/1/documents/2",
            "/v1/mandates/1/documents/2/pages/3/preview",
            "/v1/mandate-documents",
        )
        paths.forEach { path ->
            val request = MockHttpServletRequest("GET", path)
            val response = MockHttpServletResponse()
            var chained = false
            asCaller(key) { filter.doFilter(request, response) { _, _ -> chained = true } }

            assertFalse(chained, "not refused: $path")
            val captor = argumentCaptor<Exception>()
            verify(resolver).resolveException(any(), any(), anyOrNull(), captor.capture())
            assertEquals(ErrorCode.API_KEY_READ_EXCLUDED, (captor.firstValue as ForbiddenException).error.code)
            verify(log).read(
                ReadPath.entity(path), emptyMap(), 0, apiKeyId = 1L, userId = 11L,
                reason = ApiKeyLog.REASON_READ_EXCLUDED,
            )

            clearInvocations(resolver, log)
        }
    }

    @Test
    fun `an allowed read and a normal admin token pass through`() {
        asCaller(key) {
            var chained = false
            filter.doFilter(
                MockHttpServletRequest("GET", "/v1/mandates/1"),
                MockHttpServletResponse(),
            ) { _, _ -> chained = true }
            assertTrue(chained)
        }
        asCaller(admin) {
            var chained = false
            filter.doFilter(
                MockHttpServletRequest("GET", "/v1/kyc/cases"),
                MockHttpServletResponse(),
            ) { _, _ -> chained = true }
            assertTrue(chained)
        }
        verify(log, never()).read(any(), any(), any(), any(), any(), any())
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

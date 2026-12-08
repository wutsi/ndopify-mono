package com.wutsi.ndopify.security.server.servlet

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.ForbiddenException
import com.wutsi.ndopify.security.dto.ApiKeyScope
import com.wutsi.ndopify.security.dto.JwtPrincipal
import com.wutsi.ndopify.security.server.service.ApiKeyLog
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpMethod
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher
import org.springframework.security.web.util.matcher.RequestMatcher
import org.springframework.web.filter.OncePerRequestFilter
import org.springframework.web.servlet.HandlerExceptionResolver

/**
 * Refuses a key session's read — `GET` or `HEAD`, its `read-only` scope — of an identity document, payment method,
 * mandate document or KYC case, with 403 [ErrorCode.API_KEY_READ_EXCLUDED], and writes the denied read line before the
 * error response. The scope comes from the verified token, never a header; a normal `admin-console` token carries none
 * and is governed by the endpoints' own access rules, unchanged.
 *
 * The pattern list is fail-closed: each endpoint's base path and its subpaths are matched, so a typo or a missing
 * pattern leaves no identity read reachable — the test enumerates every path. Runs after
 * `ReadOnlyScopeFilter`, so a write is already refused by the time this filter looks at a read.
 */
class ExcludedReadFilter(
    private val exceptionResolver: HandlerExceptionResolver,
    private val log: ApiKeyLog,
) : OncePerRequestFilter() {
    companion object {
        private val matcher = PathPatternRequestMatcher.withDefaults()
        val EXCLUDED: List<RequestMatcher> = listOf(
            "/v1/kyc/**",
            "/v1/identifications/**",
            "/v1/payment-methods/**",
            "/v1/mandates/*/documents",
            "/v1/mandates/*/documents/**",
            "/v1/mandate-documents/**",
        ).map { matcher.matcher(it) }
    }

    override fun shouldNotFilter(request: HttpServletRequest): Boolean {
        val principal = SecurityContextHolder.getContext().authentication?.principal as? JwtPrincipal
        return principal?.getScope() != ApiKeyScope.READ_ONLY ||
            request.method !in setOf(HttpMethod.GET.name(), HttpMethod.HEAD.name())
    }

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        chain: FilterChain,
    ) {
        if (EXCLUDED.none { it.matches(request) }) {
            chain.doFilter(request, response)
            return
        }
        val principal = SecurityContextHolder.getContext().authentication?.principal as JwtPrincipal
        log.read(
            ReadPath.entity(request.requestURI),
            emptyMap(),
            0,
            apiKeyId = principal.getApiKeyId(),
            userId = principal.getUserId(),
            reason = ApiKeyLog.REASON_READ_EXCLUDED,
        )
        val ex = ForbiddenException(Error(code = ErrorCode.API_KEY_READ_EXCLUDED))
        exceptionResolver.resolveException(request, response, null, ex) ?: throw ex
    }
}

package com.wutsi.ndopify.security.server.servlet

import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.ForbiddenException
import com.wutsi.ndopify.security.dto.ApiKeyScope
import com.wutsi.ndopify.security.dto.JwtPrincipal
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.web.filter.OncePerRequestFilter
import org.springframework.web.servlet.HandlerExceptionResolver

/**
 * Refuses every non-GET/HEAD request whose verified principal carries the API key's read-only scope, with 403
 * [ErrorCode.API_KEY_READ_ONLY], before the endpoint runs. The scope comes from the verified token, never a header; a
 * normal `admin-console` token carries none and is unaffected. The read-only guard the excluded reads of #612 will
 * need is not here: that slice narrows GETs.
 *
 * It runs after `JwtAuthenticationFilter` (the principal must already be set), and its refusal goes through the same
 * `ControllerErrorHandler` as an endpoint's error.
 */
class ReadOnlyScopeFilter(private val exceptionResolver: HandlerExceptionResolver) : OncePerRequestFilter() {
    private val safeMethods = setOf("GET", "HEAD")

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        chain: FilterChain,
    ) {
        val principal = SecurityContextHolder.getContext().authentication?.principal as? JwtPrincipal
        if (principal?.getScope() == ApiKeyScope.READ_ONLY && request.method !in safeMethods) {
            val ex = ForbiddenException(Error(code = ErrorCode.API_KEY_READ_ONLY))
            exceptionResolver.resolveException(request, response, null, ex) ?: throw ex
            return
        }
        chain.doFilter(request, response)
    }
}

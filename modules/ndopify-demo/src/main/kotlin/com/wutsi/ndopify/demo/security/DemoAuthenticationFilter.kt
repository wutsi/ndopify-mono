package com.wutsi.ndopify.demo.security

import com.wutsi.ndopify.demo.world.DemoListings
import com.wutsi.ndopify.demo.world.DemoMandates
import com.wutsi.ndopify.error.dto.ErrorCode
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.web.filter.OncePerRequestFilter

/**
 * Requires a demo token (`Authorization: Bearer <token>`, verified by [DemoTokenService]) on every route but the
 * public ones, which are the server's public reads Partner Central makes before a sign-in, the sign-in link itself,
 * the refresh, which checks its own bearer, the demo's listing photos (only the committed file names), which the
 * browser loads without a token, and the purchase contract's content (its committed file name), which the e-signature
 * portal downloads without one, as from file storage. Without a valid token: `401` `AUTH_UNAUTHORIZED`, which signs
 * Partner Central out. The token itself is never logged. This check runs before routing, so a route the mock does not
 * serve, called without a token (a sign-in page's own call), answers this `401` with no `not-implemented` log line,
 * not `501`: add it to the public lists below only when it is public on the server.
 */
class DemoAuthenticationFilter(private val tokens: DemoTokenService) : OncePerRequestFilter() {
    companion object {
        const val PRINCIPAL = "com.wutsi.ndopify.demo.principal"
        private val PUBLIC_GET_PATHS = listOf(
            Regex("/demo/sign-in"),
            Regex("/demo/images/(${DemoListings.IMAGE_FILES.joinToString("|") { Regex.escape(it) }})"),
            Regex("/demo/contracts/${Regex.escape(DemoMandates.CONTRACT_CONTENT_FILE)}"),
            Regex("/v1/tenants"),
            Regex("/v1/locations(/[^/]+)?"),
        )
        private val PUBLIC_POST_PATHS = listOf(Regex("/v1/auth/refresh"))

        // The server's `ErrorResponse` for a refused token, written by hand: a filter runs before the message converters.
        private val UNAUTHORIZED_BODY = """{"error":{"code":"${ErrorCode.AUTH_UNAUTHORIZED}"}}"""

        /** The request's persona; only called on a route this filter guards, so it is always set. */
        fun principal(request: HttpServletRequest): DemoPrincipal = request.getAttribute(PRINCIPAL) as DemoPrincipal

        /** The bearer token of [request], or null. */
        fun bearer(request: HttpServletRequest): String? =
            request.getHeader(HttpHeaders.AUTHORIZATION)
                ?.takeIf { it.startsWith("Bearer ") }
                ?.removePrefix("Bearer ")
    }

    override fun shouldNotFilter(request: HttpServletRequest): Boolean {
        val paths = when (request.method) {
            "GET" -> PUBLIC_GET_PATHS
            "POST" -> PUBLIC_POST_PATHS
            else -> emptyList()
        }
        return paths.any { it.matches(request.requestURI) }
    }

    override fun doFilterInternal(request: HttpServletRequest, response: HttpServletResponse, chain: FilterChain) {
        val principal = bearer(request)?.let { tokens.verify(it) }
        if (principal == null) {
            response.status = HttpServletResponse.SC_UNAUTHORIZED
            response.contentType = MediaType.APPLICATION_JSON_VALUE
            response.characterEncoding = Charsets.UTF_8.name()
            response.writer.write(UNAUTHORIZED_BODY)
            return
        }
        request.setAttribute(PRINCIPAL, principal)
        chain.doFilter(request, response)
    }
}

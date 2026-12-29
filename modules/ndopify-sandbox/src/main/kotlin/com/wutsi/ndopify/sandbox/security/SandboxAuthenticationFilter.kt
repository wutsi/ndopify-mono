package com.wutsi.ndopify.sandbox.security

import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.sandbox.world.SandboxLeaseAgreements
import com.wutsi.ndopify.sandbox.world.SandboxListings
import com.wutsi.ndopify.sandbox.world.SandboxMandates
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.web.filter.OncePerRequestFilter

/**
 * Requires a sandbox token (`Authorization: Bearer <token>`, verified by [SandboxTokenService]) on every route but the
 * public ones, which are the server's public reads Partner Central makes before a sign-in, the sign-in link itself and
 * its command-line twin (`/sandbox/access-token`), the refresh, which checks its own bearer, the e-mail code sign-in
 * (`/v1/otp`, `/v1/auth`), the confirmation link of a public form's e-mail (`/v1/mandates/confirmation`), the public
 * site's listing URLs (`sandbox.sh web` reads them), the sandbox's listing photos (only the committed file names),
 * which the browser loads without a token, and the contracts' content (their committed file names: the purchase
 * mandate and the new lease agreements' texts with the signed lease's PDF), which the e-signature portal downloads
 * without one, as from file storage. Without a valid token: `401` `AUTH_UNAUTHORIZED`,
 * which signs Partner Central out. The token itself is never logged. This check runs before routing, so a route the
 * mock does not serve, called without a token (a sign-in page's own call), answers this `401` with no
 * `not-implemented` log line, not `501`: add it to the public lists below only when it is public on the server.
 *
 * The optional-token routes are the server's public routes that a signed-in page also calls with its token (the
 * listing and its photos, read by Partner Central and the public site; the public forms' mandate and agent creations):
 * a verified token sets the persona, as the server's `JwtAuthenticationFilter` does on `PublicEndpoints.TENANT`, and
 * a missing or foreign one (a token of another key, as a stale TEST cookie) reads as an anonymous visitor rather than
 * a `401`, since the server ignores a token it cannot decode there. Skipping these routes outright would drop the busy
 * agent's persona, and with it his draft. Neither the token nor the anonymous request is logged.
 */
class SandboxAuthenticationFilter(private val tokens: SandboxTokenService) : OncePerRequestFilter() {
    companion object {
        const val PRINCIPAL = "com.wutsi.ndopify.sandbox.principal"
        private val PUBLIC_GET_PATHS = listOf(
            Regex("/sandbox/sign-in"),
            Regex("/sandbox/access-token"),
            Regex("/sandbox/public-listings"),
            Regex("/sandbox/images/(${SandboxListings.IMAGE_FILES.joinToString("|") { Regex.escape(it) }})"),
            Regex(
                "/sandbox/contracts/(${(listOf(SandboxMandates.CONTRACT_CONTENT_FILE) + SandboxLeaseAgreements.CONTENT_FILES)
                    .joinToString("|") { Regex.escape(it) }})",
            ),
            Regex("/v1/tenants"),
            Regex("/v1/locations(/[^/]+)?"),
            Regex("/v1/mandates/confirmation"),
        )
        private val PUBLIC_POST_PATHS = listOf(
            Regex("/v1/auth/refresh"),
            Regex("/v1/otp"),
            Regex("/v1/auth"),
            Regex("/v1/mandates/confirmation"),
        )

        // Numeric ids only, so that `/v1/listings/stats` and `/v1/listings/co-brokerage` stay bearer-only
        private val OPTIONAL_GET_PATHS = listOf(Regex("/v1/listings/\\d+"), Regex("/v1/listings/\\d+/images"))
        private val OPTIONAL_POST_PATHS = listOf(Regex("/v1/mandates"), Regex("/v1/agents"))

        // The server's `ErrorResponse` for a refused token, written by hand: a filter runs before the message converters.
        private val UNAUTHORIZED_BODY = """{"error":{"code":"${ErrorCode.AUTH_UNAUTHORIZED}"}}"""

        /** The request's persona; only called on a route this filter guards, so it is always set. */
        fun principal(request: HttpServletRequest): SandboxPrincipal = request.getAttribute(PRINCIPAL) as SandboxPrincipal

        /** The request's persona, or null for an anonymous visitor on an optional-token route. */
        fun principalOrNull(request: HttpServletRequest): SandboxPrincipal? = request.getAttribute(PRINCIPAL) as SandboxPrincipal?

        /** The bearer token of [request], or null. */
        fun bearer(request: HttpServletRequest): String? =
            request.getHeader(HttpHeaders.AUTHORIZATION)
                ?.takeIf { it.startsWith("Bearer ") }
                ?.removePrefix("Bearer ")
    }

    override fun shouldNotFilter(request: HttpServletRequest): Boolean =
        matches(request, PUBLIC_GET_PATHS, PUBLIC_POST_PATHS)

    override fun doFilterInternal(request: HttpServletRequest, response: HttpServletResponse, chain: FilterChain) {
        val principal = bearer(request)?.let { tokens.verify(it) }
        if (principal == null && matches(request, OPTIONAL_GET_PATHS, OPTIONAL_POST_PATHS)) {
            chain.doFilter(request, response)
            return
        }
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

    private fun matches(request: HttpServletRequest, get: List<Regex>, post: List<Regex>): Boolean {
        val paths = when (request.method) {
            "GET" -> get
            "POST" -> post
            else -> emptyList()
        }
        return paths.any { it.matches(request.requestURI) }
    }
}

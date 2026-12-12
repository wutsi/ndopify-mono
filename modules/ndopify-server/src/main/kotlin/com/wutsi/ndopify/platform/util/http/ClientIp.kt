package com.wutsi.ndopify.platform.util.http

import com.wutsi.ndopify.common.dto.HttpHeader
import jakarta.servlet.http.HttpServletRequest
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.security.MessageDigest

/**
 * The caller's address, used as the e-mail-verification budget's per-IP bucket key only — never an authorization
 * input, and it fails open when the budget is spent.
 *
 * Heroku terminates TLS at its router and appends the address it observed to `X-Forwarded-For`, which
 * `server.forward-headers-strategy: native` (Tomcat's `RemoteIpValve`) resolves into `remoteAddr`. A web app forwards
 * the visitor's address in [HttpHeader.FORWARDED_CLIENT_IP], signed by the shared secret; that header is trusted only
 * when its [HttpHeader.FORWARDED_CLIENT_IP_SECRET] matches this bean's secret (compared in constant time), so a direct
 * caller cannot choose the bucket it is counted under. Anything else uses `remoteAddr`. A blank secret never trusts
 * the header.
 */
@Component
class ClientIp(
    @param:Value("\${ndopify.forwarded-client-ip.secret}") private val secret: String,
) {
    fun of(request: HttpServletRequest): String? =
        trusted(request) ?: request.remoteAddr?.takeIf { it.isNotBlank() }

    private fun trusted(request: HttpServletRequest): String? {
        val forwarded = request.getHeader(HttpHeader.FORWARDED_CLIENT_IP)?.trim()?.takeIf { it.isNotEmpty() }
            ?: return null
        val sent = request.getHeader(HttpHeader.FORWARDED_CLIENT_IP_SECRET) ?: return null
        if (secret.isBlank() || !MessageDigest.isEqual(sent.toByteArray(), secret.toByteArray())) return null
        return forwarded
    }
}

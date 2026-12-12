package com.wutsi.ndopify.web.core.client

import com.wutsi.ndopify.common.dto.HttpHeader
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpRequest
import org.springframework.http.client.ClientHttpRequestExecution
import org.springframework.http.client.ClientHttpRequestInterceptor
import org.springframework.http.client.ClientHttpResponse
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes

/**
 * Forwards the visitor's address to ndopify-server as `X-Forwarded-Client-IP`, together with the shared
 * `X-Forwarded-Client-IP-Secret` that makes it trusted there. The address is the incoming request's `remoteAddr`,
 * already resolved by `server.forward-headers-strategy: native` (never the raw `X-Forwarded-For`), so a page read
 * behind Heroku's router forwards the visitor rather than the router.
 *
 * The address is ndopify-server's per-IP budget key only, never an authorization input: without the secret (blank
 * here, or outside a web request) no header is added and the server counts the call under the web app's own address.
 * A header already set by the caller is left untouched.
 */
class ForwardedClientIpClientHttpRequestInterceptor(
    private val secret: String,
    private val currentRequest: () -> HttpServletRequest? = {
        (RequestContextHolder.getRequestAttributes() as? ServletRequestAttributes)?.request
    },
) : ClientHttpRequestInterceptor {
    override fun intercept(
        request: HttpRequest,
        body: ByteArray,
        execution: ClientHttpRequestExecution,
    ): ClientHttpResponse {
        if (secret.isNotBlank() && request.headers.getFirst(HttpHeader.FORWARDED_CLIENT_IP) == null) {
            currentRequest()?.remoteAddr?.takeIf { it.isNotBlank() }?.let { ip ->
                request.headers.set(HttpHeader.FORWARDED_CLIENT_IP, ip)
                request.headers.set(HttpHeader.FORWARDED_CLIENT_IP_SECRET, secret)
            }
        }
        return execution.execute(request, body)
    }
}

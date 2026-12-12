package com.wutsi.ndopify.web.core.client

import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.http.HttpRequest
import org.springframework.http.client.ClientHttpRequestExecution
import org.springframework.http.client.ClientHttpRequestInterceptor
import org.springframework.http.client.ClientHttpResponse

/**
 * Logs every outgoing REST call: HTTP method, full URL (query parameters included) and latency.
 * The call is logged even when it fails with an I/O error, so slow timeouts stay visible.
 *
 * A `token` query parameter is a credential (a confirmation or a customer link): its value is replaced with `***`
 * before the line is written, so a full URL never puts it in the logs (SEC-4, PRIV-13).
 */
class LoggingClientHttpRequestInterceptor(
    private val logger: Logger = LoggerFactory.getLogger(LoggingClientHttpRequestInterceptor::class.java),
) : ClientHttpRequestInterceptor {
    override fun intercept(
        request: HttpRequest,
        body: ByteArray,
        execution: ClientHttpRequestExecution,
    ): ClientHttpResponse {
        val start = System.nanoTime()
        var response: ClientHttpResponse? = null
        try {
            response = execution.execute(request, body)
            return response
        } finally {
            val latencyMillis = (System.nanoTime() - start) / 1_000_000
            logger.info(">>> ${request.method} ${redact(request.uri)} ${response?.statusCode} [${latencyMillis}ms]")
        }
    }

    /** The URL with every `token` query parameter's value masked; the rest of the query is kept as it was. */
    private fun redact(uri: java.net.URI): String {
        val query = uri.rawQuery ?: return uri.toString()
        val redacted = query.split("&").joinToString("&") { param ->
            if (param.substringBefore('=').equals("token", ignoreCase = true)) {
                "${param.substringBefore('=')}=***"
            } else {
                param
            }
        }
        if (redacted == query) {
            return uri.toString()
        }
        val url = uri.toString()
        val queryStart = url.indexOf('?') + 1
        val fragmentStart = url.indexOf('#', queryStart)
        val suffix = if (fragmentStart >= 0) url.substring(fragmentStart) else ""
        return url.substring(0, queryStart) + redacted + suffix
    }
}

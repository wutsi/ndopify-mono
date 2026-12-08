package com.wutsi.ndopify.security.server.servlet

import com.fasterxml.jackson.databind.ObjectMapper
import com.wutsi.ndopify.security.dto.ApiKeyScope
import com.wutsi.ndopify.security.dto.JwtPrincipal
import com.wutsi.ndopify.security.server.service.ApiKeyLog
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpMethod
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.web.filter.OncePerRequestFilter
import org.springframework.web.util.ContentCachingResponseWrapper

/**
 * Writes one [ApiKeyLog.read] line per `GET` a key session makes, then copies the cached body back. The line carries
 * the request's own query parameters — never the response body, a record field, the key or the access token — and the
 * number of rows the response returned: the first array field's size, 1 for a single record, 0 on a denial or an empty
 * page. A denial's reason is the error code the response carries; a thrown chain is logged as `http_500` before it is
 * rethrown. A normal `admin-console` token, a `POST` and the key's own `/v1/api-keys` reads (`whoami`) are not
 * logged here: the first by the scope, the last by #611's own line.
 *
 * The response is cached only for the bounded page the API returns (at most 100 records) and is always copied back, so
 * the caller receives the body unchanged.
 */
class ReadAccessLogFilter(private val log: ApiKeyLog, private val json: ObjectMapper) : OncePerRequestFilter() {
    override fun shouldNotFilter(request: HttpServletRequest): Boolean {
        val principal = SecurityContextHolder.getContext().authentication?.principal as? JwtPrincipal
        return principal?.getScope() != ApiKeyScope.READ_ONLY ||
            request.method != HttpMethod.GET.name() ||
            request.requestURI.startsWith("/v1/api-keys")
    }

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        chain: FilterChain,
    ) {
        val principal = SecurityContextHolder.getContext().authentication?.principal as JwtPrincipal
        val wrapper = ContentCachingResponseWrapper(response)
        var failure = false
        try {
            chain.doFilter(request, wrapper)
        } catch (ex: Exception) {
            failure = true
            throw ex
        } finally {
            val status = if (failure) 500 else wrapper.status
            val body = wrapper.contentAsByteArray
            log.read(
                entity = ReadPath.entity(request.requestURI),
                filters = request.parameterMap.mapValues { (_, values) -> values.toList() },
                resultCount = count(body, status),
                apiKeyId = principal.getApiKeyId(),
                userId = principal.getUserId(),
                reason = reason(body, status),
            )
            wrapper.copyBodyToResponse()
        }
    }

    private fun count(body: ByteArray, status: Int): Int {
        if (status !in 200..299 || body.isEmpty()) {
            return 0
        }
        return runCatching {
            json.readTree(body)?.firstOrNull { it.isArray }?.size() ?: 1
        }.getOrDefault(1)
    }

    private fun reason(body: ByteArray, status: Int): String? {
        if (status in 200..299) {
            return null
        }
        return runCatching {
            json.readTree(body)?.path("error")?.path("code")?.asText(null)
        }.getOrNull() ?: "http_$status"
    }
}

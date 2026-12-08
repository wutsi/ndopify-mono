package com.wutsi.ndopify.cli

import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.wutsi.ndopify.error.dto.ErrorResponse
import com.wutsi.ndopify.refdata.dto.ApplicationCode
import com.wutsi.ndopify.refdata.dto.AuthType
import com.wutsi.ndopify.refdata.dto.SearchTenantResponse
import com.wutsi.ndopify.refdata.dto.Tenant
import com.wutsi.ndopify.security.dto.ApiKey
import com.wutsi.ndopify.security.dto.ApiKeyScope
import com.wutsi.ndopify.security.dto.AuthenticateRequest
import com.wutsi.ndopify.security.dto.AuthenticateResponse
import com.wutsi.ndopify.security.dto.CreateApiKeyRequest
import com.wutsi.ndopify.security.dto.CreateApiKeyResponse
import com.wutsi.ndopify.security.dto.ExchangeApiKeyRequest
import com.wutsi.ndopify.security.dto.SearchApiKeyResponse
import com.wutsi.ndopify.security.dto.WhoAmIResponse
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/** The JSON mapper the CLI shares: it ignores unknown fields and omits nulls, like the server's responses. */
internal val jsonMapper = jacksonObjectMapper()
    .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
    .setSerializationInclusion(JsonInclude.Include.NON_NULL)

/**
 * The ndopify-server calls the CLI makes. Every URL is built from the configured base URL; a non-2xx becomes an
 * [ApiCallException] carrying the server's error code (or null when the body was not an error). A key travels in a
 * request body, never a URL; no exception message carries the password, the key or a token.
 */
class ApiClient(private val serverUrl: String, private val transport: HttpTransport) {
    private val base: String = serverUrl.trimEnd('/')

    /** The public tenant list, used to resolve a domain name to its id. */
    fun tenants(): List<Tenant> =
        read(send(get("/v1/tenants")), SearchTenantResponse::class.java).tenants

    /** Signs in as an admin of [tenantId] with a password, returning the access token. */
    fun signIn(tenantId: Long, email: String, password: String): String {
        val request = AuthenticateRequest(
            email = email,
            applicationCode = ApplicationCode.ADMIN_CONSOLE,
            authType = AuthType.PASSWORD,
            secret = password,
        )
        val response = send(
            post(
                "/v1/auth",
                jsonMapper.writeValueAsString(request),
                mapOf("X-Tenant-ID" to tenantId.toString()),
            ),
        )
        return read(response, AuthenticateResponse::class.java).accessToken
    }

    /** Mints a read-only key; the response is the only place its plaintext appears. */
    fun mint(token: String, label: String): CreateApiKeyResponse {
        val request = CreateApiKeyRequest(label = label, scope = ApiKeyScope.READ_ONLY)
        return read(
            send(post("/v1/api-keys", jsonMapper.writeValueAsString(request), bearer(token))),
            CreateApiKeyResponse::class.java,
        )
    }

    fun keys(token: String): SearchApiKeyResponse =
        read(send(get("/v1/api-keys", bearer(token))), SearchApiKeyResponse::class.java)

    fun revoke(token: String, id: Long): ApiKey =
        read(send(post("/v1/api-keys/$id/revoke", null, bearer(token))), ApiKey::class.java)

    /** Exchanges a key for a short-lived read-only session; the key travels in the body. */
    fun exchange(apiKey: String, tenantId: Long): String {
        val request = ExchangeApiKeyRequest(apiKey = apiKey)
        val response = send(
            post(
                "/v1/api-keys/exchange",
                jsonMapper.writeValueAsString(request),
                mapOf("X-Tenant-ID" to tenantId.toString()),
            ),
        )
        return read(response, AuthenticateResponse::class.java).accessToken
    }

    fun whoAmI(token: String): WhoAmIResponse =
        read(send(get("/v1/api-keys/me", bearer(token))), WhoAmIResponse::class.java)

    /**
     * One search of [path]: a GET carrying every filter pair, the page and the bearer token. The token travels in a
     * header, never the URL; the filter names are [Entities]'s own.
     */
    fun search(token: String, path: String, filters: Map<String, List<String>>, limit: Int, offset: Int): String =
        send(get("$path?${query(filters, limit, offset)}", bearer(token))).body

    /** One record at [path]/[id], the id's path segment encoded. */
    fun get(token: String, path: String, id: String): String =
        send(get("$path/${encodePath(id)}", bearer(token))).body

    private fun query(filters: Map<String, List<String>>, limit: Int, offset: Int): String {
        val parts = mutableListOf<String>()
        filters.forEach { (name, values) -> values.forEach { parts += "${encode(name)}=${encode(it)}" } }
        parts += "limit=$limit"
        parts += "offset=$offset"
        return parts.joinToString("&")
    }

    private fun encode(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8)

    private fun encodePath(id: String): String = encode(id).replace("+", "%20")

    private fun get(path: String, headers: Map<String, String> = emptyMap()): HttpRequest =
        HttpRequest(method = "GET", url = "$base$path", headers = headers + mapOf("Accept" to JSON))

    private fun post(path: String, body: String?, headers: Map<String, String> = emptyMap()): HttpRequest =
        HttpRequest(
            method = "POST",
            url = "$base$path",
            headers = headers + mapOf("Accept" to JSON, "Content-Type" to JSON),
            body = body,
        )

    private fun bearer(token: String): Map<String, String> = mapOf("Authorization" to "Bearer $token")

    private fun send(request: HttpRequest): HttpResponse {
        val response = try {
            transport.execute(request)
        } catch (ex: UnreachableException) {
            // Report the configured server, not the endpoint: one plain line naming what could not be reached.
            throw UnreachableException(serverUrl, ex.cause ?: ex)
        }
        if (response.status !in 200..299) {
            val code = runCatching {
                jsonMapper.readValue(response.body, ErrorResponse::class.java).error.code
            }.getOrNull()
            throw ApiCallException(code, response.status)
        }
        return response
    }

    private fun <T> read(response: HttpResponse, type: Class<T>): T =
        jsonMapper.readValue(response.body, type)

    private companion object {
        const val JSON = "application/json"
    }
}

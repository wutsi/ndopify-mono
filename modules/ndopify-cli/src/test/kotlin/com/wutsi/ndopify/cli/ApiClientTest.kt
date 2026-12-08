package com.wutsi.ndopify.cli

import com.wutsi.ndopify.security.dto.CreateApiKeyResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ApiClientTest {
    private val token = "token-123"

    private fun ok(body: String = "{}"): HttpResponse = HttpResponse(200, body)

    @Test
    fun `signIn - posts the password in the body, never the URL`() {
        var captured: HttpRequest? = null
        val client = ApiClient(
            "https://api.example.com/",
            FakeTransport { request ->
                captured = request
                ok("""{"accessToken":"$token"}""")
            },
        )

        assertEquals(token, client.signIn(1, "admin@example.com", "p@ss"))

        val request = captured!!
        assertEquals("POST", request.method)
        assertEquals("https://api.example.com/v1/auth", request.url)
        assertEquals("1", request.headers["X-Tenant-ID"])
        assertTrue(request.body!!.contains("\"applicationCode\":\"admin-console\""))
        assertTrue(request.body!!.contains("\"authType\":\"PASSWORD\""))
        assertTrue(request.body!!.contains("\"email\":\"admin@example.com\""))
        assertTrue(request.body!!.contains("\"secret\":\"p@ss\""))
        assertTrue(!request.url.contains("p@ss"))
    }

    @Test
    fun `mint, list, revoke, exchange and whoAmI - the method, URL, headers and body`() {
        val requests = mutableListOf<HttpRequest>()
        val client = ApiClient(
            "https://api.example.com",
            FakeTransport { request ->
                requests += request
                when (request.url.substringAfter("https://api.example.com")) {
                    "/v1/api-keys" -> ok("""{"key":{"id":4},"apiKey":"ndk_1.secret"}""")
                    "/v1/api-keys/4/revoke" -> ok("""{"id":4,"state":"REVOKED"}""")
                    "/v1/api-keys/exchange" -> ok("""{"accessToken":"$token"}""")
                    "/v1/api-keys/me" -> ok("""{"userId":11}""")
                    else -> ok("""{"apiKeys":[]}""")
                }
            },
        )

        val minted = client.mint(token, "laptop")
        assertEquals(4L, minted.key.id)
        assertEquals("ndk_1.secret", minted.apiKey)
        val list = client.keys(token)
        assertEquals(emptyList(), list.apiKeys)
        client.revoke(token, 4)
        assertEquals(token, client.exchange("ndk_1.secret", 1))
        assertEquals(11L, client.whoAmI(token).userId)

        val mint = requests.first { it.url.endsWith("/v1/api-keys") && it.method == "POST" }
        assertEquals("Bearer $token", mint.headers["Authorization"])
        assertTrue(mint.body!!.contains("\"label\":\"laptop\""))
        assertTrue(mint.body!!.contains("\"scope\":\"read-only\""))

        val listRequest = requests.first { it.url.endsWith("/v1/api-keys") && it.method == "GET" }
        assertEquals("Bearer $token", listRequest.headers["Authorization"])

        val revoke = requests.first { it.url.endsWith("/v1/api-keys/4/revoke") }
        assertEquals("POST", revoke.method)
        assertEquals("Bearer $token", revoke.headers["Authorization"])

        val exchange = requests.first { it.url.endsWith("/v1/api-keys/exchange") }
        assertEquals("POST", exchange.method)
        assertEquals("1", exchange.headers["X-Tenant-ID"])
        assertTrue(exchange.body!!.contains("\"apiKey\":\"ndk_1.secret\""))
        assertTrue(!exchange.url.contains("ndk_1"))

        val who = requests.first { it.url.endsWith("/v1/api-keys/me") }
        assertEquals("GET", who.method)
        assertEquals("Bearer $token", who.headers["Authorization"])
    }

    @Test
    fun `search - the get, bearer, path, filter pairs and page`() {
        var sent: HttpRequest? = null
        val client = ApiClient(
            "https://api.example.com/",
            FakeTransport {
                sent = it
                HttpResponse(200, """{"mandates":[]}""")
            },
        )

        val body = client.search(
            "tok",
            "/v1/mandates",
            linkedMapOf("status" to listOf("APPROVED"), "id" to listOf("1", "2")),
            limit = 5,
            offset = 10,
        )

        assertEquals("""{"mandates":[]}""", body)
        assertEquals("GET", sent!!.method)
        assertEquals("https://api.example.com/v1/mandates?status=APPROVED&id=1&id=2&limit=5&offset=10", sent!!.url)
        assertEquals("Bearer tok", sent!!.headers["Authorization"])
        assertEquals("application/json", sent!!.headers["Accept"])
        assertNull(sent!!.body)
        assertFalse(sent!!.url.contains("tok"))
    }

    @Test
    fun `get - the path segment is encoded and the body returned`() {
        var sent: HttpRequest? = null
        val client = ApiClient(
            "https://api.example.com",
            FakeTransport {
                sent = it
                HttpResponse(200, """{"contract":{}}""")
            },
        )

        assertEquals("""{"contract":{}}""", client.get("tok", "/v1/contracts", "c 1"))
        assertEquals("GET", sent!!.method)
        assertEquals("https://api.example.com/v1/contracts/c%201", sent!!.url)
        assertEquals("Bearer tok", sent!!.headers["Authorization"])
        assertNull(sent!!.body)
    }

    @Test
    fun `read errors are ApiCallException with the code`() {
        val client = ApiClient(
            "https://api.example.com",
            FakeTransport { HttpResponse(403, """{"error":{"code":"API_KEY_READ_EXCLUDED"}}""") },
        )

        val ex = assertFailsWith<ApiCallException> {
            client.search("tok", "/v1/payment-methods", emptyMap(), limit = 5, offset = 0)
        }
        assertEquals("API_KEY_READ_EXCLUDED", ex.code)
        assertEquals(403, ex.status)
    }

    @Test
    fun `an error body becomes the error code`() {
        val client = ApiClient(
            "https://api.example.com",
            FakeTransport { HttpResponse(401, """{"error":{"code":"API_KEY_EXPIRED"}}""") },
        )

        val ex = assertFailsWith<ApiCallException> { client.whoAmI(token) }
        assertEquals("API_KEY_EXPIRED", ex.code)
        assertEquals(401, ex.status)
    }

    @Test
    fun `a non-JSON error becomes a null code`() {
        val client = ApiClient(
            "https://api.example.com",
            FakeTransport { HttpResponse(500, "boom") },
        )

        val ex = assertFailsWith<ApiCallException> { client.whoAmI(token) }
        assertEquals(null, ex.code)
        assertEquals(500, ex.status)
    }

    @Test
    fun `a trailing slash in the server URL is normalised`() {
        var captured: HttpRequest? = null
        val client = ApiClient(
            "https://api.example.com/",
            FakeTransport { request ->
                captured = request
                ok("""{"accessToken":"$token"}""")
            },
        )

        client.signIn(1, "admin@example.com", "p@ss")

        assertEquals("https://api.example.com/v1/auth", captured!!.url)
    }

    @Test
    fun `an unreachable transport is reported with the configured server`() {
        val client = ApiClient(
            "https://api.example.com/",
            FakeTransport { throw UnreachableException("endpoint", java.io.IOException("boom")) },
        )

        val ex = assertFailsWith<UnreachableException> { client.tenants() }
        assertEquals("https://api.example.com/", ex.serverUrl)
        assertEquals("boom", ex.cause?.message)
    }
}

package com.wutsi.ndopify.cli

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class HttpTransportTest {
    private lateinit var server: HttpServer
    private var baseUrl: String = ""
    private var receivedHeader: String? = null

    @BeforeTest
    fun start() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            receivedHeader = exchange.requestHeaders.getFirst("X-Test")
            val body = exchange.requestBody.bufferedReader().readText()
            val answer = if (exchange.requestMethod == "POST") body else "hello"
            val bytes = answer.toByteArray()
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        baseUrl = "http://127.0.0.1:${server.address.port}"
    }

    @AfterTest
    fun stop() = server.stop(0)

    @Test
    fun `get - returns the status and body`() {
        val response = JdkHttpTransport().execute(HttpRequest("GET", "$baseUrl/hello"))

        assertEquals(200, response.status)
        assertEquals("hello", response.body)
    }

    @Test
    fun `post - sends the body and the headers`() {
        val response = JdkHttpTransport().execute(
            HttpRequest("POST", "$baseUrl/echo", mapOf("X-Test" to "value"), """{"a":1}"""),
        )

        assertEquals(200, response.status)
        assertEquals("""{"a":1}""", response.body)
        assertEquals("value", receivedHeader)
    }

    @Test
    fun `a connection failure is an UnreachableException`() {
        val ex = kotlin.test.assertFailsWith<UnreachableException> {
            JdkHttpTransport().execute(HttpRequest("GET", "http://127.0.0.1:1/"))
        }

        assertEquals("http://127.0.0.1:1/", ex.serverUrl)
    }
}

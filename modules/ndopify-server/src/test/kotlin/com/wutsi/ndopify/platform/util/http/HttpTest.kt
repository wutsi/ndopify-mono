package com.wutsi.ndopify.platform.util.http

import tools.jackson.databind.json.JsonMapper
import java.net.ServerSocket
import java.net.http.HttpClient
import java.net.http.HttpTimeoutException
import java.time.Duration
import kotlin.concurrent.thread
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HttpTest {
    // Accepts connections but never answers
    private lateinit var server: ServerSocket

    @BeforeTest
    fun setUp() {
        server = ServerSocket(0)
    }

    @AfterTest
    fun tearDown() {
        server.close()
    }

    private fun http(readTimeout: Duration?) = Http(
        client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build(),
        objectMapper = JsonMapper(),
        readTimeout = readTimeout,
    )

    private fun url() = "http://localhost:${server.localPort}/test"

    @Test
    fun `get times out`() {
        assertFailsWith<HttpTimeoutException> {
            http(Duration.ofMillis(200)).get(url(), Map::class.java, emptyMap())
        }
    }

    @Test
    fun `post times out`() {
        assertFailsWith<HttpTimeoutException> {
            http(Duration.ofMillis(200)).post(url(), mapOf("a" to "b"), Map::class.java, emptyMap())
        }
    }

    @Test
    fun `AC7 - getBytes reads bounded bytes and fails without leaking the URI`() {
        withResponse("HTTP/1.1 200 OK\r\nContent-Length: 4\r\nConnection: close\r\n\r\nabcd") { port ->
            val bytes = http(Duration.ofSeconds(5))
                .getBytes("http://localhost:$port/bot123:secret/file", emptyMap(), 4)

            assertTrue(bytes.contentEquals("abcd".toByteArray()))
        }
        withResponse("HTTP/1.1 200 OK\r\nContent-Length: 10\r\nConnection: close\r\n\r\n0123456789") { port ->
            val uri = "http://localhost:$port/bot123:secret/file"

            val exception = assertFailsWith<HttpException> {
                http(Duration.ofSeconds(5)).getBytes(uri, emptyMap(), 5)
            }

            assertFalse(exception.message!!.contains("123:secret"), exception.message)
            assertFalse(exception.message!!.contains("/bot"), exception.message)
        }
        withResponse("HTTP/1.1 500 Internal Server Error\r\nContent-Length: 3\r\nConnection: close\r\n\r\nerr") { port ->
            val uri = "http://localhost:$port/bot123:secret/file"

            val exception = assertFailsWith<HttpException> {
                http(Duration.ofSeconds(5)).getBytes(uri, emptyMap(), 100)
            }

            assertEquals(500, exception.statusCode)
            assertFalse(exception.message!!.contains("123:secret"), exception.message)
            assertFalse(exception.message!!.contains("/bot"), exception.message)
        }
    }

    private fun withResponse(response: String, block: (Int) -> Unit) {
        val local = ServerSocket(0)
        val worker = thread(start = true) {
            try {
                local.accept().use { socket ->
                    socket.soTimeout = 5_000
                    val reader = socket.getInputStream().bufferedReader()
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isEmpty()) break
                    }
                    socket.getOutputStream().write(response.toByteArray())
                    socket.getOutputStream().flush()
                }
            } catch (_: Exception) {
                // The client may close early when it stops reading at the cap
            }
        }
        try {
            block(local.localPort)
        } finally {
            local.close()
            worker.join(1_000)
        }
    }
}

package com.wutsi.ndopify.config

import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Drives `.github/scripts/wait-for-health.sh` against a real loopback HTTP server: it fails naming the URL and the
 * last status when HTTP 200 never comes, and retries until the endpoint answers HTTP 200.
 */
class WaitForHealthScriptTest {
    private class Result(val exitCode: Int, val output: String, val requests: Int)

    private fun run(statusOf: (Int) -> Int, timeout: String): Result {
        val requests = AtomicInteger()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/actuator/health") { exchange ->
            val status = statusOf(requests.getAndIncrement())
            exchange.sendResponseHeaders(status, -1)
            exchange.close()
        }
        server.start()
        try {
            val url = "http://127.0.0.1:${server.address.port}/actuator/health"
            val process = ProcessBuilder("bash", ".github/scripts/wait-for-health.sh", url, timeout)
                .directory(File("../.."))
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().readText()
            return Result(process.waitFor(), output, requests.get())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `AC1 - the wait script fails when the endpoint never answers HTTP 200`() {
        val result = run({ 503 }, "0")
        assertEquals(1, result.exitCode, result.output)
        assertTrue(result.output.contains("/actuator/health"), "the output does not name the URL: ${result.output}")
        assertTrue(result.output.contains("503"), "the output does not name the last status: ${result.output}")
    }

    @Test
    fun `AC1 - the wait script passes once the endpoint answers HTTP 200`() {
        val result = run({ attempt -> if (attempt == 0) 503 else 200 }, "30")
        assertEquals(0, result.exitCode, result.output)
        assertTrue(result.output.contains("HTTP 200"), "the output does not report HTTP 200: ${result.output}")
        assertTrue(result.requests >= 2, "the script did not retry: ${result.requests} request(s)")
    }
}

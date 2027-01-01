package com.wutsi.ndopify.security.server.endpoint

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The Python QA warm-up (`scripts/qa-warmup.py`) against local stub apps. */
class QaWarmupScriptTest {
    @Test
    fun `AC2 - the warm-up waits out a booting app's 503 and exits 0 only after every app answers HTTP 200`() {
        val server = StubApp(failures = 1)
        val partnerCentral = StubApp(failures = 2)
        try {
            val run = runWarmup(listOf(server.url, partnerCentral.url))

            assertEquals(0, run.exitCode, run.output)
            assertTrue(server.requests.get() >= 2, "server requests: ${server.requests.get()}")
            assertTrue(
                partnerCentral.requests.get() >= 3,
                "partner-central requests: ${partnerCentral.requests.get()}",
            )
            assertTrue(run.stdout.contains("warmed up ${server.url}"), run.stdout)
            assertTrue(run.stdout.contains("warmed up ${partnerCentral.url}"), run.stdout)
        } finally {
            server.stop()
            partnerCentral.stop()
        }
    }

    @Test
    fun `AC2 - the warm-up exits non-zero naming each app and its last status when none answers HTTP 200 in time`() {
        val down = StubApp(failures = Int.MAX_VALUE)
        try {
            val unreachable = "http://127.0.0.1:${freePort()}"
            val run = runWarmupWithinOneSecond(listOf(down.url, unreachable))

            assertNotEquals(0, run.exitCode, run.output)
            assertTrue(run.stderr.contains(down.url), run.stderr)
            assertTrue(run.stderr.contains("HTTP 503"), run.stderr)
            assertTrue(run.stderr.contains(unreachable), run.stderr)
            assertTrue(run.stderr.contains("request failed"), run.stderr)
        } finally {
            down.stop()
        }
    }

    @Test
    fun `AC2 - the warm-up without an app URL prints its usage and exits non-zero`() {
        val run = runWarmup(emptyList())

        assertNotEquals(0, run.exitCode, run.output)
        assertTrue(run.stderr.contains("usage: qa-warmup.py <url> [<url> ...]"), run.stderr)
    }

    private fun runWarmup(urls: List<String>): Run =
        run(listOf("python3", "../../scripts/qa-warmup.py") + urls)

    // The script's timeout is a module constant, patched here so the refusal test does not wait 300 s.
    private fun runWarmupWithinOneSecond(urls: List<String>): Run {
        val code = """
            import importlib.util, sys
            spec = importlib.util.spec_from_file_location("qa_warmup", "../../scripts/qa-warmup.py")
            module = importlib.util.module_from_spec(spec)
            spec.loader.exec_module(module)
            module.TIMEOUT_SECONDS = 1
            sys.exit(module.main(["qa-warmup.py"] + sys.argv[1:]))
        """.trimIndent()
        return run(listOf("python3", "-c", code) + urls)
    }

    private fun run(command: List<String>): Run {
        val process = ProcessBuilder(command).start()
        val stdout = StringBuilder()
        val stderr = StringBuilder()
        val outReader = Thread { process.inputStream.bufferedReader().use { stdout.append(it.readText()) } }
        val errReader = Thread { process.errorStream.bufferedReader().use { stderr.append(it.readText()) } }
        outReader.start()
        errReader.start()
        assertTrue(process.waitFor(60, TimeUnit.SECONDS), "the warm-up timed out")
        outReader.join(5000)
        errReader.join(5000)
        return Run(process.exitValue(), stdout.toString(), stderr.toString())
    }

    private fun freePort(): Int = ServerSocket(0).use { it.localPort }

    private data class Run(val exitCode: Int, val stdout: String, val stderr: String) {
        val output: String get() = "$stdout\n$stderr"
    }

    private class StubApp(private val failures: Int) {
        val requests = AtomicInteger()
        private val server: HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val url: String get() = "http://127.0.0.1:${server.address.port}"

        init {
            server.createContext("/actuator/health") { exchange ->
                try {
                    val status = if (requests.incrementAndGet() <= failures) 503 else 200
                    val body = if (status == 200) """{"status":"UP"}""" else "Application Error"
                    val bytes = body.toByteArray(Charsets.UTF_8)
                    exchange.responseHeaders.add("Content-Type", "application/json")
                    exchange.sendResponseHeaders(status, bytes.size.toLong())
                    exchange.responseBody.use { it.write(bytes) }
                } finally {
                    exchange.close()
                }
            }
            server.start()
        }

        fun stop() = server.stop(0)
    }
}

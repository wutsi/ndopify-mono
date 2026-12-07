package com.wutsi.ndopify.cli

import java.io.ByteArrayOutputStream
import java.io.PrintStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MainTest {
    private fun run(
        args: Array<String> = emptyArray(),
        environment: Map<String, String> = mapOf("NDOPIFY_SERVER_URL" to "https://api.example.com"),
        version: String = "1.2.3",
    ): Triple<Int, String, String> {
        val out = ByteArrayOutputStream()
        val err = ByteArrayOutputStream()
        val code = Main.run(args, environment, PrintStream(out, true), PrintStream(err, true), version)
        return Triple(code, out.toString(), err.toString())
    }

    @Test
    fun `run - JSON on stdout by default`() {
        val (code, out, err) = run()

        assertEquals(0, code)
        assertEquals(
            """{"version":"1.2.3","serverUrl":"https://api.example.com","apiKeyConfigured":false}""" + "\n",
            out,
        )
        assertEquals("", err)
    }

    @Test
    fun `run - --pretty renders the human form`() {
        val (code, out, err) = run(args = arrayOf("--pretty"))

        assertEquals(0, code)
        assertEquals("ndopify 1.2.3\nserver: https://api.example.com\napi key: not configured\n", out)
        assertEquals("", err)
    }

    @Test
    fun `run - a bad configuration is one line on stderr, no stdout, exit 1`() {
        val (code, out, err) = run(environment = emptyMap())

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals("ndopify: missing NDOPIFY_SERVER_URL: set it to the ndopify-server base URL\n", err)
    }

    @Test
    fun `run - an unknown option is one line on stderr, exit 1`() {
        val (code, out, err) = run(args = arrayOf("--nope"))

        assertEquals(1, code)
        assertEquals("", out)
        assertEquals("ndopify: unknown option: --nope\n", err)
    }

    @Test
    fun `run - the key's value is reported but never printed`() {
        val secret = "super-secret"
        val (code, out, err) = run(
            environment = mapOf(
                "NDOPIFY_SERVER_URL" to "https://api.example.com",
                "NDOPIFY_API_KEY" to secret,
            ),
        )

        assertEquals(0, code)
        assertTrue(out.contains("\"apiKeyConfigured\":true"))
        assertFalse(out.contains(secret))
        assertFalse(err.contains(secret))
    }

    @Test
    fun `run - the default version is the classpath version`() {
        val out = ByteArrayOutputStream()
        val err = ByteArrayOutputStream()
        val code = Main.run(
            emptyArray(),
            mapOf("NDOPIFY_SERVER_URL" to "https://api.example.com"),
            PrintStream(out, true),
            PrintStream(err, true),
        )

        assertEquals(0, code)
        assertTrue(out.toString().contains("\"version\":\"dev\""))
        assertEquals("", err.toString())
    }
}

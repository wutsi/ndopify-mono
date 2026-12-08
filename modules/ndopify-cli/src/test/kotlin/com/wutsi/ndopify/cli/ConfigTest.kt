package com.wutsi.ndopify.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ConfigTest {
    @Test
    fun `read - a missing server URL is a configuration error`() {
        val result = ConfigReader.read(emptyMap())

        assertEquals(
            "missing NDOPIFY_SERVER_URL: set it to the ndopify-server base URL",
            assertIs<ConfigResult.Invalid>(result).message,
        )
    }

    @Test
    fun `read - a blank server URL is a configuration error`() {
        assertIs<ConfigResult.Invalid>(ConfigReader.read(mapOf("NDOPIFY_SERVER_URL" to "  ")))
    }

    @Test
    fun `read - a relative server URL is a configuration error`() {
        val result = ConfigReader.read(mapOf("NDOPIFY_SERVER_URL" to "localhost:8080"))

        assertEquals(
            "invalid NDOPIFY_SERVER_URL: expected an absolute http(s) URL",
            assertIs<ConfigResult.Invalid>(result).message,
        )
    }

    @Test
    fun `read - a non-http scheme is a configuration error`() {
        assertIs<ConfigResult.Invalid>(ConfigReader.read(mapOf("NDOPIFY_SERVER_URL" to "ftp://api.example.com")))
    }

    @Test
    fun `read - a URL without a host is a configuration error`() {
        assertIs<ConfigResult.Invalid>(ConfigReader.read(mapOf("NDOPIFY_SERVER_URL" to "https://")))
    }

    @Test
    fun `read - a URL and no key are valid, with the key absent`() {
        val config = assertIs<ConfigResult.Valid>(
            ConfigReader.read(mapOf("NDOPIFY_SERVER_URL" to " https://api.example.com ")),
        ).config

        assertEquals("https://api.example.com", config.serverUrl)
        assertFalse(config.apiKeyConfigured)
    }

    @Test
    fun `read - a key is reported configured and a blank key is not`() {
        assertTrue(
            assertIs<ConfigResult.Valid>(
                ConfigReader.read(
                    mapOf(
                        "NDOPIFY_SERVER_URL" to "https://api.example.com",
                        "NDOPIFY_API_KEY" to "super-secret",
                    ),
                ),
            ).config.apiKeyConfigured,
        )
        assertFalse(
            assertIs<ConfigResult.Valid>(
                ConfigReader.read(
                    mapOf(
                        "NDOPIFY_SERVER_URL" to "https://api.example.com",
                        "NDOPIFY_API_KEY" to " ",
                    ),
                ),
            ).config.apiKeyConfigured,
        )
    }
}

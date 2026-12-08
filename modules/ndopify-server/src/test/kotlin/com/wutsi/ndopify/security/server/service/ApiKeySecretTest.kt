package com.wutsi.ndopify.security.server.service

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ApiKeySecretTest {
    @Test
    fun `generate - 43 URL-safe characters, unique`() {
        val secrets = (1..100).map { ApiKeySecret.generate() }
        assertEquals(100, secrets.toSet().size)
        assertTrue(secrets.all { it.matches(Regex("[A-Za-z0-9_-]{43}")) })
    }

    @Test
    fun `hash - the lowercase SHA-256 hex of the secret`() {
        assertEquals(
            "2bb80d537b1da3e38bd30361aa855686bde0eacd7162fef6a25fe97bf527a25b",
            ApiKeySecret.hash("secret"),
        )
    }

    @Test
    fun `format and parse - round-trip with the tenant in the key`() {
        val key = ApiKeySecret.format(12, "A".repeat(43))
        assertEquals("ndk_12.${"A".repeat(43)}", key)
        assertEquals(ApiKeySecret.Parsed(12, "A".repeat(43)), ApiKeySecret.parse(key))
    }

    @Test
    fun `parse - rejects a foreign prefix, a non-numeric tenant, a short secret and a trailing part`() {
        assertNull(ApiKeySecret.parse("sk_1.${"A".repeat(43)}"))
        assertNull(ApiKeySecret.parse("ndk_x.${"A".repeat(43)}"))
        assertNull(ApiKeySecret.parse("ndk_1.${"A".repeat(42)}"))
        assertNull(ApiKeySecret.parse("ndk_1.${"A".repeat(43)}.extra"))
        assertNull(ApiKeySecret.parse(""))
    }
}

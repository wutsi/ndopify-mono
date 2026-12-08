package com.wutsi.ndopify.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs

class KeyTest {
    @Test
    fun `read - missing and blank name the variable, never a value`() {
        assertEquals(
            "missing NDOPIFY_API_KEY: set it to the key printed by 'ndopify key mint'",
            assertIs<KeyResult.Invalid>(KeyReader.read(emptyMap())).message,
        )
        assertIs<KeyResult.Invalid>(KeyReader.read(mapOf("NDOPIFY_API_KEY" to " ")))
    }

    @Test
    fun `read - a valid key carries its tenant`() {
        val value = "ndk_12.${"A".repeat(43)}"
        val key = assertIs<KeyResult.Valid>(KeyReader.read(mapOf("NDOPIFY_API_KEY" to value))).key
        assertEquals(12L, key.tenantId)
        assertEquals(value, key.value)
    }

    @Test
    fun `read - a malformed key is one message and never echoes the value`() {
        val result = assertIs<KeyResult.Invalid>(KeyReader.read(mapOf("NDOPIFY_API_KEY" to "secret-thing")))
        assertEquals("invalid NDOPIFY_API_KEY: expected ndk_<tenant>.<secret>", result.message)
        assertFalse(result.message.contains("secret-thing"))
    }

    @Test
    fun `read - a tenant id too large for a Long is invalid`() {
        val result = assertIs<KeyResult.Invalid>(
            KeyReader.read(mapOf("NDOPIFY_API_KEY" to "ndk_9999999999999999999.${"A".repeat(43)}")),
        )
        assertEquals("invalid NDOPIFY_API_KEY: expected ndk_<tenant>.<secret>", result.message)
    }
}

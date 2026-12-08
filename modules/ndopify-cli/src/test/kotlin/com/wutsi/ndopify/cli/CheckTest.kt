package com.wutsi.ndopify.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class CheckTest {
    @Test
    fun `json - the stable keys in order`() {
        assertEquals(
            """{"version":"1.2.3","serverUrl":"https://api.example.com","apiKeyConfigured":false}""",
            Check.json(CliConfig("https://api.example.com", false), "1.2.3"),
        )
        assertEquals(
            """{"version":"1.2.3","serverUrl":"https://api.example.com","apiKeyConfigured":true}""",
            Check.json(CliConfig("https://api.example.com", true), "1.2.3"),
        )
    }

    @Test
    fun `pretty - the version, server and key presence as lines`() {
        assertEquals(
            "ndopify 1.2.3\nserver: https://api.example.com\napi key: not configured",
            Check.pretty(CliConfig("https://api.example.com", false), "1.2.3"),
        )
        assertEquals(
            "ndopify 1.2.3\nserver: https://api.example.com\napi key: configured",
            Check.pretty(CliConfig("https://api.example.com", true), "1.2.3"),
        )
    }

    @Test
    fun `check - no output carries a terminal colour`() {
        assertFalse(Check.json(CliConfig("https://api.example.com", true), "1.2.3").contains("\u001B"))
        assertFalse(Check.pretty(CliConfig("https://api.example.com", true), "1.2.3").contains("\u001B"))
    }
}

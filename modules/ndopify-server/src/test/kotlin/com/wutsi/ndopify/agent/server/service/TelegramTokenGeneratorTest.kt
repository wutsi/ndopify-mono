package com.wutsi.ndopify.agent.server.service

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class TelegramTokenGeneratorTest {
    private val generator = TelegramTokenGenerator()

    @Test
    fun `the token is 43 url-safe characters`() {
        assertTrue(Regex("[A-Za-z0-9_-]{43}").matches(generator.generate()))
    }

    @Test
    fun `every token differs`() {
        val tokens = mutableSetOf<String>()

        repeat(100) { tokens.add(generator.generate()) }

        assertEquals(100, tokens.size)
    }

    @Test
    fun `the hash is a stable 64-character lowercase hex`() {
        val token = generator.generate()

        assertEquals(generator.hash(token), generator.hash(token))
        assertTrue(Regex("[0-9a-f]{64}").matches(generator.hash(token)))
    }

    @Test
    fun `another token has another hash`() {
        assertNotEquals(generator.hash(generator.generate()), generator.hash(generator.generate()))
    }

    @Test
    fun `isToken accepts a generated token and refuses the old codes and malformed values`() {
        assertTrue(generator.isToken(generator.generate()))
        assertFalse(generator.isToken("123456"))
        assertFalse(generator.isToken("0123456789abcdefghijklmnopqrstuvwxyzABCDEF"))
        assertFalse(generator.isToken("0123456789abcdefghijklmnopqrstuvwxyzABCDEFGH"))
        assertFalse(generator.isToken("0123456789abcdefghijklmnopqrstuvwxyzABCDEFG="))
        assertFalse(generator.isToken("0123456789abcdefghijklmnopqrstuvwxyzABCDEF+"))
    }
}

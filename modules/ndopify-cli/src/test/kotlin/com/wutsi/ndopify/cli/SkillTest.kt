package com.wutsi.ndopify.cli

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SkillTest {
    private val text = Skill.text()

    @Test
    fun `the skill names itself and when to use it`() {
        assertTrue(text.startsWith("---\n"))
        assertTrue(text.contains("\nname: ndopify\n"))
        assertTrue(text.contains("\ndescription: "))
        assertTrue(text.contains("ndopify"))
    }

    @Test
    fun `the command reference names every command the CLI offers`() {
        listOf("ndopify whoami", "ndopify search", "ndopify get", "ndopify key").forEach {
            assertTrue(text.contains(it), "missing command: $it")
        }
        listOf("--limit", "--offset", "--pretty").forEach {
            assertTrue(text.contains(it), "missing flag: $it")
        }
    }

    @Test
    fun `the investigation loop proves the key, searches narrowly, follows ids and answers with ids`() {
        listOf("whoami", "search", "get", "ids", "narrow").forEach {
            assertTrue(text.contains(it), "missing loop step: $it")
        }
    }

    @Test
    fun `the safety rules forbid the key, bulk extraction, identity and writes`() {
        assertTrue(text.contains("Never read, echo, log or paste"))
        assertTrue(text.contains("whole tenant"))
        assertTrue(text.contains("one tenant per key", ignoreCase = true))
        assertTrue(text.contains("identity documents"))
        assertTrue(text.contains("signature evidence"))
        assertTrue(text.contains("read-only"))
        assertTrue(text.contains("no write command"))
        assertFalse(text.contains("echo \$NDOPIFY_API_KEY"))
    }
}

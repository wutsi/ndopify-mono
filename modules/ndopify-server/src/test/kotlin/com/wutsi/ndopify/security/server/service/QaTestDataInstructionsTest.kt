package com.wutsi.ndopify.security.server.service

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class QaTestDataInstructionsTest {
    private val agentsFile = File("../..", "AGENTS.md")
    private val agents = agentsFile.readText()

    @Test
    fun `AC6 - the agent instructions state the TEST data rule`() {
        val start = agents.indexOf("- **TEST checks**")
        assertTrue(start >= 0, "AGENTS.md has no TEST checks rule")
        val end = agents.indexOf("\n- **", start + 1)
        val rule = agents.substring(start, if (end < 0) agents.length else end)

        listOf("QA persona", "invented", "through the product", "clean-up", "secret", "token").forEach { phrase ->
            assertTrue(phrase in rule, "the TEST checks rule does not mention '$phrase': $rule")
        }
        assertTrue(agentsFile.readBytes().size <= 15000, "AGENTS.md exceeds its 15,000-byte budget")
    }
}

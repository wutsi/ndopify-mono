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

    @Test
    fun `AC10 - the server README, AGENTS and CONTRIBUTING document the QA personas, the starting states and the check environment`() {
        val readme = File("README.md").readText()
        listOf(
            "buyer",
            "awaiting-mandate",
            "cancelled-lease",
            "ended offer",
            "Mailpit",
            "max-new-searches-per-day",
            "scripts/qa-fixtures/",
        ).forEach { phrase ->
            assertTrue(readme.contains(phrase), "the server README does not mention '$phrase'")
        }

        val start = agents.indexOf("- **Verification on TEST**")
        assertTrue(start >= 0, "AGENTS.md has no Verification on TEST rule")
        val end = agents.indexOf("\n- **", start + 1)
        val rule = agents.substring(start, if (end < 0) agents.length else end)
        listOf("MAILPIT_SERVER_URL", "MAILPIT_USER", "MAILPIT_PASSWORD").forEach { name ->
            assertTrue(name in rule, "the Verification on TEST rule does not name $name")
        }
        assertTrue(agentsFile.readBytes().size <= 15000, "AGENTS.md exceeds its 15,000-byte budget")

        val contributing = File("../..", "CONTRIBUTING.md").readText()
        listOf("MAILPIT_SERVER_URL", "MAILPIT_USER", "MAILPIT_PASSWORD").forEach { name ->
            assertTrue(contributing.contains(name), "CONTRIBUTING.md does not name $name")
        }
    }

    @Test
    fun `AC7 - the server README documents the second-agent persona, the widened guard and the two-Agent clean-up`() {
        val readme = File("README.md").readText()
        listOf(
            "second-agent",
            "qa-second-agent.sql",
            "six fixed QA personas",
            "decline",
            "Buyer's Agent",
            "Ville Test Nouvelle",
        ).forEach { phrase ->
            assertTrue(readme.contains(phrase), "the server README does not mention '$phrase'")
        }
    }
}

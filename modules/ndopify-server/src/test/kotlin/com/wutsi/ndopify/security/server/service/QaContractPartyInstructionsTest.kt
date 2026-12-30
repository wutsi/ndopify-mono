package com.wutsi.ndopify.security.server.service

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class QaContractPartyInstructionsTest {
    private val agents = File("../..", "AGENTS.md").readText()

    @Test
    fun `AC8 - the agent instructions state the TEST-only contract-party signing exception`() {
        val start = agents.indexOf("- **Contract signing**")
        assertTrue(start >= 0, "AGENTS.md has no Contract signing rule")
        val end = agents.indexOf("\n- **", start + 1)
        val rule = agents.substring(start, if (end < 0) agents.length else end)

        assertTrue("contract-party" in rule, rule)
        assertTrue("QA persona" in rule, rule)
        assertTrue("TEST only" in rule, rule)
    }
}

package com.wutsi.ndopify.onboarding.server.domain

import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OnboardingDraftPolicyTest {
    private val now = Date(1_800_000_000_000L)

    private fun draft(modifiedAt: Date) = OnboardingDraftEntity(id = 10L, agentId = 20L, modifiedAt = modifiedAt)

    @Test
    fun `AC5 - the expiry cutoff is measured in the configured hours`() {
        for (ttl in listOf(48, 24, 72)) {
            val policy = OnboardingDraftPolicy(ttl)
            assertEquals(ttl, policy.ttlHours())
            assertEquals(Date(now.time - ttl * 3_600_000L), policy.cutoff(now))
        }
    }

    @Test
    fun `AC8 - the shared expiry policy uses the configured system-wide window and treats exactly the cutoff as active for both drafts and position selections`() {
        for (ttl in listOf(48, 24, 72)) {
            val policy = OnboardingDraftPolicy(ttl)
            val cutoff = policy.cutoff(now)
            assertFalse(policy.isExpired(cutoff, now), "selection at the cutoff ($ttl h) still active")
            assertFalse(policy.isExpired(draft(cutoff), now), "draft at the cutoff ($ttl h) still active")
            assertFalse(policy.isExpired(Date(cutoff.time + 1), now), "one millisecond after the cutoff is fresh")
            assertTrue(policy.isExpired(Date(cutoff.time - 1), now), "one millisecond before the cutoff is expired")
            assertTrue(policy.isExpired(draft(Date(cutoff.time - 1)), now), "draft one millisecond before is expired")
        }
    }

    @Test
    fun `AC5 - a draft is expired only strictly before the cutoff`() {
        val policy = OnboardingDraftPolicy(48)
        val cutoff = policy.cutoff(now)

        assertFalse(policy.isExpired(draft(cutoff), now), "at the cutoff still active")
        assertFalse(
            policy.isExpired(draft(Date(cutoff.time + 1)), now),
            "one millisecond after the cutoff is fresh",
        )
        assertTrue(
            policy.isExpired(draft(Date(cutoff.time - 1)), now),
            "one millisecond before the cutoff is expired",
        )
    }
}

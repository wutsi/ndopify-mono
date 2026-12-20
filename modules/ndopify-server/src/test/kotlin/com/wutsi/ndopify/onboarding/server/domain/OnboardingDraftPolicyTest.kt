package com.wutsi.ndopify.onboarding.server.domain

import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OnboardingDraftPolicyTest {
    private val now = Date(1_800_000_000_000L)

    private fun tenant(ttlHours: Int) = TenantEntity(id = 1L, onboardingDraftTtlHours = ttlHours)

    private fun draft(modifiedAt: Date) = OnboardingDraftEntity(id = 10L, agentId = 20L, modifiedAt = modifiedAt)

    @Test
    fun `AC5 - the expiry cutoff is measured in the tenant's configured hours`() {
        for (ttl in listOf(48, 24, 72)) {
            val tenant = tenant(ttl)
            assertEquals(ttl, OnboardingDraftPolicy.ttlHours(tenant))
            assertEquals(Date(now.time - ttl * 3_600_000L), OnboardingDraftPolicy.cutoff(tenant, now))
        }
        val defaultTenant = TenantEntity(id = 1L)
        assertEquals(TenantEntity.DEFAULT_ONBOARDING_DRAFT_TTL_HOURS, OnboardingDraftPolicy.ttlHours(defaultTenant))
        assertEquals(Date(now.time - 48L * 3_600_000L), OnboardingDraftPolicy.cutoff(defaultTenant, now))
    }

    @Test
    fun `AC5 - a draft is expired only strictly before the cutoff`() {
        val tenant = tenant(48)
        val cutoff = OnboardingDraftPolicy.cutoff(tenant, now)

        assertFalse(OnboardingDraftPolicy.isExpired(draft(cutoff), tenant, now), "at the cutoff still active")
        assertFalse(
            OnboardingDraftPolicy.isExpired(draft(Date(cutoff.time + 1)), tenant, now),
            "one millisecond after the cutoff is fresh",
        )
        assertTrue(
            OnboardingDraftPolicy.isExpired(draft(Date(cutoff.time - 1)), tenant, now),
            "one millisecond before the cutoff is expired",
        )
        assertEquals(
            Date(cutoff.time - 1),
            Date(OnboardingDraftPolicy.cutoff(tenant, now).time - 1),
        )
    }
}

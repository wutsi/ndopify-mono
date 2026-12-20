package com.wutsi.ndopify.onboarding.server.domain

import com.wutsi.ndopify.refdata.server.domain.TenantEntity
import java.util.Date

/**
 * The onboarding draft expiry rule shared by the conversation and the cleanup job: a draft untouched strictly longer
 * than its tenant's configured window is expired; at exactly the cutoff it is still active.
 */
object OnboardingDraftPolicy {
    private const val MILLIS_PER_HOUR = 3_600_000L

    /** The expiry window of [tenant] in hours. */
    fun ttlHours(tenant: TenantEntity): Int = tenant.onboardingDraftTtlHours

    /** The instant before which a draft is expired for [tenant] at [now]. */
    fun cutoff(tenant: TenantEntity, now: Date): Date =
        Date(now.time - ttlHours(tenant) * MILLIS_PER_HOUR)

    /** Whether [draft] was last touched strictly before [cutoff]; a draft at the exact cutoff is still active. */
    fun isExpired(draft: OnboardingDraftEntity, tenant: TenantEntity, now: Date): Boolean =
        draft.modifiedAt.before(cutoff(tenant, now))
}

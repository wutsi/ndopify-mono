package com.wutsi.ndopify.onboarding.server.domain

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.util.Date

/**
 * The system-wide onboarding draft expiry rule shared by the entry intro, the conversation and the cleanup job: the
 * window is read from `ndopify.onboarding.draft.ttl-hours` (48 h in application.yml), and a draft untouched strictly
 * longer than that window is expired; at exactly the cutoff it is still active.
 */
@Service
class OnboardingDraftPolicy(
    @param:Value("\${ndopify.onboarding.draft.ttl-hours}") private val ttlHours: Int,
) {
    companion object {
        private const val MILLIS_PER_HOUR = 3_600_000L
    }

    /** The configured expiry window in hours. */
    fun ttlHours(): Int = ttlHours

    /** The instant before which a draft is expired at [now]. */
    fun cutoff(now: Date): Date = Date(now.time - ttlHours() * MILLIS_PER_HOUR)

    /** Whether [draft] was last touched strictly before [cutoff]; a draft at the exact cutoff is still active. */
    fun isExpired(draft: OnboardingDraftEntity, now: Date): Boolean =
        draft.modifiedAt.before(cutoff(now))
}

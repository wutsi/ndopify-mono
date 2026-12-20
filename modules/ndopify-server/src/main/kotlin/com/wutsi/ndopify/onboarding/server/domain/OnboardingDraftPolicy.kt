package com.wutsi.ndopify.onboarding.server.domain

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.util.Date

/**
 * The system-wide expiry rule shared by onboarding drafts (entry intro, conversation, cleanup job) and the pending
 * position-capture selection: the window is read from `ndopify.onboarding.draft.ttl-hours` (48 h in application.yml),
 * and something last touched strictly longer than that window is expired; at exactly the cutoff it is still active.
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

    /** Whether something last touched at [modifiedAt] is strictly before [cutoff]; at the exact cutoff it is active. */
    fun isExpired(modifiedAt: Date, now: Date): Boolean =
        modifiedAt.before(cutoff(now))

    /** Whether [draft] was last touched strictly before [cutoff]; a draft at the exact cutoff is still active. */
    fun isExpired(draft: OnboardingDraftEntity, now: Date): Boolean =
        isExpired(draft.modifiedAt, now)
}

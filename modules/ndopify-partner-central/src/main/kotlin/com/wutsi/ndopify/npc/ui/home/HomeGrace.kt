package com.wutsi.ndopify.npc.ui.home

import java.time.Duration
import java.time.Instant

/** The Espace agent's grace window: what ended at or after [from] stays on the home (#724, #726, #732). */
object HomeGrace {
    /** The inclusive cutoff: [now] minus [days] days. */
    fun from(now: Long, days: Long): Instant = Instant.ofEpochMilli(now).minus(Duration.ofDays(days))

    /** True when [endedAt] (ms) is at or after [from]; false without an end. */
    fun within(endedAt: Long?, from: Instant): Boolean = endedAt != null && endedAt >= from.toEpochMilli()
}

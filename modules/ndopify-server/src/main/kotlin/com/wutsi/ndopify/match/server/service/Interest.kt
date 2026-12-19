package com.wutsi.ndopify.match.server.service

import com.wutsi.ndopify.match.server.domain.MatchEntity

/**
 * The match of a (mandate, listing) pair a customer asked for on a listing's public page, and whether the row moved to
 * the interest's status now (ACCEPTED for a proven request, PROPOSED for an unproven one; [changed] = false: the row
 * was already answered, or already proposed, and is left as is). What moved is created or reopened; the caller
 * notifies the customer only once (booking link or proposal), and the 24-hour interest nudge tells the agent later
 * when the liked listing still has no visit.
 */
data class Interest(
    val match: MatchEntity,
    val changed: Boolean,
)

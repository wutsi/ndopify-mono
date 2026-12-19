package com.wutsi.ndopify.mandate.server.event

/**
 * The customer of [mandateId] asked for [listingId] on its public page, and already has a SEARCH mandate of the same city
 * and listing type: the new search would be a duplicate, so the listing is attached to that mandate instead (a match at
 * the customer's request, see `MatchInterestService`). Published in the creation's transaction.
 *
 * [accepted] tells which path the interest takes: `true` when the request proved it speaks for the customer (a
 * brand-new e-mail, or the caller's own token), so the match is recorded ACCEPTED and the customer e-mailed its
 * booking link (the 24-hour interest nudge tells the agent later when no visit is booked); `false` when it didn't, so
 * the listing is only proposed to the customer and is never kept as the search's origin.
 */
data class ExistingSearchInterestEvent(
    val mandateId: Long,
    val listingId: Long,
    val tenantId: Long,
    val accepted: Boolean,
)

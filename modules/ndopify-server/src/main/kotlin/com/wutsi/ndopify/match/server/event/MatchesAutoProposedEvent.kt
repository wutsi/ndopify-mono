package com.wutsi.ndopify.match.server.event

/**
 * Published by `MatchAutoProposalService` once it proposed a mandate's own matches to its customer without the agent
 * acting ([matchIds], of one mandate, one notification). Carries ids rather than the entities, so the listener reloads
 * what it needs. [tenantId] is the matches' tenant, since the listener runs on a thread that has none.
 */
data class MatchesAutoProposedEvent(
    val matchIds: List<Long>,
    val tenantId: Long,
)

package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.mandate.server.domain.AssignmentEntity

/** Why [MandateDispatcher.dispatch] made no assignment. */
enum class DispatchReason {
    MANDATE_NOT_FOUND,
    NOT_PENDING,
    ALREADY_PENDING,
    OVERDUE_MANUAL,
    NIGHT,
    NO_CANDIDATE,
    MAX_EXPIRATIONS_MANUAL,
}

/**
 * Why [MandateDispatcher] passed an agent over. The candidate filters report the first rule they hit. In-memory only
 * (logs, diagnostics, tests), never persisted.
 *
 * - [DECLINED]: declined the mandate; never offered it again.
 * - [EXPIRED]: let an assignment on the mandate expire; left out of the first pass, but can be offered it again by the
 *   fallback (`expired-fallback`).
 * - [MAX_REOFFERS]: let it expire more than `expired-fallback.max-reoffers` times; not offered it again.
 */
enum class CandidateRuleOut {
    SELF,
    DECLINED,
    AT_CAPACITY,
    MAX_PENDING,
    EXPIRED,
    MAX_REOFFERS,
}

/**
 * Which pass of [MandateDispatcher] found the assignment's agent: the ranking ([PRIMARY]), or the fallback over the agents
 * whose assignment on the mandate expired ([FALLBACK_EXPIRED]). Logged lowercase, never persisted.
 */
enum class AssignmentSource {
    PRIMARY,
    FALLBACK_EXPIRED,
}

/** A candidate that passed the filters, with its total score and the value of each factor, for logs only. */
data class CandidateScore(
    val agent: AgentEntity,
    val total: Double,
    val neighborhood: Double,
    val fairness: Double,
    val rating: Double,
    val responsiveness: Double,
    val capacity: Double,
    val jitter: Double,
)

/** What the candidate search and the scoring saw, for the summary and for tests. */
data class DispatchDiagnostics(
    val candidateCount: Int,
    val excluded: Map<CandidateRuleOut, Int>,
    val eligible: List<CandidateScore>,
)

/** The outcome of [MandateDispatcher.dispatchResult]. */
sealed interface DispatchResult {
    data class Offered(
        val assignment: AssignmentEntity,
        val diagnostics: DispatchDiagnostics,
        val source: AssignmentSource = AssignmentSource.PRIMARY,
    ) : DispatchResult

    data class Skipped(
        val reason: DispatchReason,
        val detail: String = "",
        val diagnostics: DispatchDiagnostics? = null,
    ) : DispatchResult
}

/** The PENDING assignment, or null when nothing was offered. */
val DispatchResult.assignmentOrNull: AssignmentEntity?
    get() = (this as? DispatchResult.Offered)?.assignment

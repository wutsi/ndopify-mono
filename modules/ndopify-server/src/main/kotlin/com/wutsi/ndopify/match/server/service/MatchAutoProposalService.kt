package com.wutsi.ndopify.match.server.service

import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.match.server.dao.MatchRepository
import com.wutsi.ndopify.match.server.domain.MatchEntity
import com.wutsi.ndopify.match.server.event.MatchesAutoProposedEvent
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import java.time.Clock
import java.util.Date

/**
 * Auto-proposes the matches an agent left untouched for `after-hours`: the customer receives the same proposal e-mail
 * as a manual propose and can answer it. Only the agent's own inventory is proposed (never a co-brokerage match, which
 * waits for the agent's explicit decision), and with `after-hours` at 0 an own match is due on the next run. Each
 * mandate is proposed in its own transaction ([MatchProposalService.propose]), so a failure, or an agent answering
 * meanwhile (optimistic lock), skips that mandate only. Called by `MatchJobs.autoPropose` for the whole batch (the
 * fallback), and by `MatchEventListener` right after a matching run, scoped to the mandate or the listing it matched.
 */
@Service
class MatchAutoProposalService(
    private val dao: MatchRepository,
    private val proposalService: MatchProposalService,
    private val clock: Clock,
    @param:Value("\${ndopify.match.auto-propose.after-hours}") private val afterHours: Long,
    @param:Value("\${ndopify.match.auto-propose.batch-size}") private val batchSize: Int,
    private val eventPublisher: ApplicationEventPublisher,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(MatchAutoProposalService::class.java)
        const val MAX_PER_PROPOSAL = 20 // ProposeMatchRequest.matchIds: @Size(max = 20)
        private const val HOUR_MILLIS = 3_600_000L
    }

    fun autoProposeDue(): Int =
        due(mandateId = null, listingId = null).groupBy { it.mandate.id!! }.values.sumOf { matches -> propose(matches) }

    /** Proposes the due own matches of [mandateId], the 20 best-ranked; returns how many were proposed. */
    fun autoProposeMandate(mandateId: Long): Int {
        val matches = due(mandateId = mandateId, listingId = null)
        return if (matches.isEmpty()) 0 else propose(matches)
    }

    /**
     * Proposes, for each mandate with a due own match on [listingId], all of that mandate's due own matches; returns
     * how many were proposed.
     */
    fun autoProposeListing(listingId: Long): Int =
        due(mandateId = null, listingId = listingId)
            .map { it.mandate.id!! }
            .distinct()
            .sumOf { autoProposeMandate(it) }

    private fun due(mandateId: Long?, listingId: Long?): List<MatchEntity> {
        // created_at is a whole-second DATETIME (MySQL rounds it half up): compare at that precision, so a match
        // created by the run that just committed is due now and not stored up to a second ahead of the cut-off
        val cutoff = clock.millis() - afterHours * HOUR_MILLIS
        val before = Date((cutoff + 500) / 1000 * 1000)
        return dao.findStalled(
            status = MatchStatus.ACTIVE,
            before = before,
            mandateStatus = MandateStatus.APPROVED,
            listingStatus = ListingStatus.PUBLISHED,
            mandateId = mandateId,
            listingId = listingId,
            page = PageRequest.of(0, batchSize),
        )
    }

    private fun propose(matches: List<MatchEntity>): Int {
        val mandateId = matches.first().mandate.id!!
        val ids = matches
            .sortedWith(
                compareByDescending<MatchEntity> { it.rankingScore }
                    .thenByDescending { it.score }
                    .thenBy { it.id ?: Long.MAX_VALUE },
            )
            .take(MAX_PER_PROPOSAL)
            .map { it.id!! }
        val proposed = try {
            proposalService.propose(ids)
            LOGGER.info("Mandate#$mandateId - Auto-proposed ${ids.size} match(es)")
            ids.size
        } catch (ex: Exception) {
            // The agent answered, the mandate closed, the listing was taken down... The next run sees the new state
            LOGGER.warn("Mandate#$mandateId - Unable to auto-propose its matches", ex)
            return 0
        }
        publish(mandateId, matches, ids)
        return proposed
    }

    // The proposal is committed: a rejected publish (an executor at capacity) loses the notification, never the count
    private fun publish(mandateId: Long, matches: List<MatchEntity>, ids: List<Long>) {
        try {
            eventPublisher.publishEvent(
                MatchesAutoProposedEvent(matchIds = ids, tenantId = matches.first().tenantId!!),
            )
        } catch (ex: Exception) {
            LOGGER.warn("Mandate#$mandateId - Auto-proposed ${ids.size} match(es) but failed to notify the agent", ex)
        }
    }
}

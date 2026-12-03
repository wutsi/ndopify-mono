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
 * meanwhile (optimistic lock), skips that mandate only. Called by `MatchJobs.autoPropose`.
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

    fun autoProposeDue(): Int {
        val before = Date(clock.millis() - afterHours * HOUR_MILLIS)
        val stalled = dao.findStalled(
            status = MatchStatus.ACTIVE,
            before = before,
            mandateStatus = MandateStatus.APPROVED,
            listingStatus = ListingStatus.PUBLISHED,
            page = PageRequest.of(0, batchSize),
        )
        return stalled.groupBy { it.mandate.id!! }.values.sumOf { matches -> propose(matches) }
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

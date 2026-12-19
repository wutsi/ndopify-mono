package com.wutsi.ndopify.match.server.service

import com.wutsi.ndopify.mandate.server.service.MandateService
import com.wutsi.ndopify.match.server.event.MatchInterestAcceptedEvent
import com.wutsi.ndopify.match.server.event.MatchProposedEvent
import com.wutsi.ndopify.platform.logger.KVLogger
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * A customer's interest in a listing, asked for on the listing's public page, on a search it already has. When the
 * request proves it speaks for the customer, records the match ACCEPTED (see [MatchService.acceptInterest]; a search
 * that isn't approved yet is accepted at once too) and e-mails it its booking link once the interest changed. The
 * search's agent is told nothing immediately: `MatchInterestNudgeService` nudges it once after the configured delay
 * when the liked listings still have no visit. When it doesn't, records the pair PROPOSED (see
 * [MatchService.proposeInterest]) and e-mails the customer the proposal ([MatchProposedEvent]): the agent learns
 * nothing until the customer answers it (`MatchAnsweredNotifier`).
 *
 * Returns null when nothing can be recorded (a search without an agent yet, a listing no longer published, the
 * customer's own property). A trusted search without an agent keeps the listing as its `originListingId`
 * (`MandateService.create`), and `proposeOrigin` accepts it once the search is approved: the interest isn't lost. An
 * untrusted request keeps no origin, so its approval accepts nothing.
 */
@Service
class MatchInterestService(
    private val matchService: MatchService,
    private val mandateService: MandateService,
    private val eventPublisher: ApplicationEventPublisher,
    private val logger: KVLogger,
) {
    /**
     * A request that proved it speaks for the customer. Returns the match's id, or null when nothing could be accepted
     * (see the class KDoc).
     */
    @Transactional
    fun registerInterest(mandateId: Long, listingId: Long): Long? {
        val interest = matchService.acceptInterest(mandateId, listingId) ?: return null
        val match = interest.match
        logger.add("match_id", match.id)
        logger.add("match_changed", interest.changed)
        if (interest.changed) {
            eventPublisher.publishEvent(MatchInterestAcceptedEvent(match.id!!, match.tenantId!!))
        }
        return match.id
    }

    /**
     * A request that didn't prove it speaks for the customer: records the pair PROPOSED (see
     * [MatchService.proposeInterest]), e-mails the customer the proposal after commit ([MatchProposedEvent]) and tells
     * the search's agent nothing, so a stranger can't steer its pipeline. Returns the match's id, or null when nothing
     * could be proposed (see the class KDoc).
     */
    @Transactional
    fun proposeInterest(mandateId: Long, listingId: Long): Long? {
        val interest = matchService.proposeInterest(mandateId, listingId) ?: return null
        val match = interest.match
        logger.add("match_id", match.id)
        logger.add("match_changed", interest.changed)
        if (interest.changed) {
            eventPublisher.publishEvent(MatchProposedEvent(matchIds = listOf(match.id!!), tenantId = match.tenantId!!))
        }
        return match.id
    }

    /**
     * The mandate an approval just made APPROVED had a search seeded from a listing: accepts the match of that listing
     * (no immediate agent message: the 24-hour interest nudge owns it when the listing still has no visit) and e-mails
     * the customer its booking link. Null when it has no origin, the listing is gone or no longer published, or it's
     * the customer's own property.
     */
    @Transactional
    fun proposeOrigin(mandateId: Long): Long? {
        val mandate = mandateService.findByIdOrNull(mandateId) ?: return null
        val listingId = mandate.originListingId ?: return null
        val interest = matchService.acceptInterest(mandateId, listingId) ?: return null
        val match = interest.match
        logger.add("origin_match_id", match.id)
        logger.add("origin_match_changed", interest.changed)
        if (interest.changed) {
            eventPublisher.publishEvent(MatchInterestAcceptedEvent(match.id!!, match.tenantId!!))
        }
        return match.id
    }
}

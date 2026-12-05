package com.wutsi.ndopify.match.server.event

import com.wutsi.ndopify.listing.server.event.ListingPublishedEvent
import com.wutsi.ndopify.mandate.server.event.MandateApprovedEvent
import com.wutsi.ndopify.match.server.service.MatchAutoProposalService
import com.wutsi.ndopify.match.server.service.MatchInterestService
import com.wutsi.ndopify.match.server.service.MatchProposalService
import com.wutsi.ndopify.match.server.service.MatchService
import com.wutsi.ndopify.platform.logger.DefaultKVLogger
import com.wutsi.ndopify.platform.logger.KVLoggerThreadLocal
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener

/**
 * Matches a search mandate once it's APPROVED, and a listing once it's PUBLISHED, against the agent's inventory / open
 * searches. Lets the mandate and listing domains stay unaware of matches. E-mails the customer a match once proposed,
 * the booking link once an interest asked for on a listing is accepted, and again when the agent resends it, and tells
 * the agent once its customer answers one, and tells the agent when its own matches were proposed without it.
 *
 * Runs on an executor thread once the approval / publication is committed, so a matching failure never fails, nor
 * rolls back, it: it's only logged (`POST /v1/matches/run` re-runs a mandate). That thread has no request: the tenant
 * and a logger are set on it for the duration of the call, and removed afterwards since the executor threads are
 * reused.
 *
 * Once a run has committed its matches, the agent's own due matches are proposed at once (the same
 * [MatchAutoProposalService] path as the job, scoped to the mandate / listing), so a customer no longer waits for the
 * next run of `MatchJobs.autoPropose`, which stays the fallback for what this misses.
 */
@Component
class MatchEventListener(
    private val service: MatchService,
    private val proposalService: MatchProposalService,
    private val interestService: MatchInterestService,
    private val autoProposalService: MatchAutoProposalService,
) {
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onMandateApproved(event: MandateApprovedEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", MandateApprovedEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("mandate_id", event.mandateId)

            val count = service.matchMandate(event.mandateId)
            logger.add("match_count", count)
            // A search seeded from a listing: its listing is accepted at once, the customer asked for it
            val originMatchId = interestService.proposeOrigin(event.mandateId)
            logger.add("origin_match_id", originMatchId)
            logger.add("auto_proposed_count", autoProposalService.autoProposeMandate(event.mandateId))
            logger.add("success", true)
        } catch (ex: Exception) {
            logger.add("success", false)
            logger.setException(ex)
        } finally {
            logger.log()
            TenantContext.remove()
            KVLoggerThreadLocal.remove()
        }
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onListingPublished(event: ListingPublishedEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", ListingPublishedEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("listing_id", event.listingId)

            val count = service.matchListing(event.listingId)
            logger.add("match_count", count)
            logger.add("auto_proposed_count", autoProposalService.autoProposeListing(event.listingId))
            logger.add("success", true)
        } catch (ex: Exception) {
            logger.add("success", false)
            logger.setException(ex)
        } finally {
            logger.log()
            TenantContext.remove()
            KVLoggerThreadLocal.remove()
        }
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onMatchProposed(event: MatchProposedEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", MatchProposedEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("match_ids", event.matchIds)

            proposalService.sendProposedEmail(event.matchIds)
            logger.add("success", true)
        } catch (ex: Exception) {
            logger.add("success", false)
            logger.setException(ex)
        } finally {
            logger.log()
            TenantContext.remove()
            KVLoggerThreadLocal.remove()
        }
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onMatchResent(event: MatchResentEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", MatchResentEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("match_id", event.matchId)

            proposalService.sendResentEmail(event.matchId)
            logger.add("success", true)
        } catch (ex: Exception) {
            logger.add("success", false)
            logger.setException(ex)
        } finally {
            logger.log()
            TenantContext.remove()
            KVLoggerThreadLocal.remove()
        }
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onMatchInterestAccepted(event: MatchInterestAcceptedEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", MatchInterestAcceptedEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("match_id", event.matchId)

            proposalService.sendAcceptedEmail(event.matchId)
            logger.add("success", true)
        } catch (ex: Exception) {
            logger.add("success", false)
            logger.setException(ex)
        } finally {
            logger.log()
            TenantContext.remove()
            KVLoggerThreadLocal.remove()
        }
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun onMatchAnswered(event: MatchAnsweredEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", MatchAnsweredEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("match_id", event.matchId)

            proposalService.sendAnsweredNotification(event.matchId)
            logger.add("success", true)
        } catch (ex: Exception) {
            logger.add("success", false)
            logger.setException(ex)
        } finally {
            logger.log()
            TenantContext.remove()
            KVLoggerThreadLocal.remove()
        }
    }

    /**
     * Tells the agent its own inventory was proposed to its customer; the auto-proposal job publishes outside a
     * transaction, once the proposal is committed, hence `fallbackExecution`.
     */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    fun onMatchesAutoProposed(event: MatchesAutoProposedEvent) {
        val logger = DefaultKVLogger()
        KVLoggerThreadLocal.set(logger)
        TenantContext.set(event.tenantId)
        try {
            logger.add("event", MatchesAutoProposedEvent::class.java.simpleName)
            logger.add("tenant_id", event.tenantId)
            logger.add("match_ids", event.matchIds)

            proposalService.sendAutoProposedNotification(event.matchIds)
            logger.add("success", true)
        } catch (ex: Exception) {
            logger.add("success", false)
            logger.setException(ex)
        } finally {
            logger.log()
            TenantContext.remove()
            KVLoggerThreadLocal.remove()
        }
    }
}

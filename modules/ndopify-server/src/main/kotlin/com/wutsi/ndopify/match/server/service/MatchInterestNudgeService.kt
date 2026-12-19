package com.wutsi.ndopify.match.server.service

import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.listing.dto.ListingStatus
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.match.dto.MatchStatus
import com.wutsi.ndopify.match.server.dao.MatchRepository
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.data.domain.PageRequest
import org.springframework.orm.ObjectOptimisticLockingFailureException
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.time.Clock
import java.util.Date

/**
 * Nudges the agents whose customers liked listings on their public pages that still have no visit: one message per
 * search, listing every still-pending liked listing of that search, once the oldest un-nudged like was answered at
 * least `delay-hours` ago, whose mandate is APPROVED and listing PUBLISHED, oldest due first, at most `batch-size`
 * searches per run. A visit of any status on a match excludes it forever; a search with none left sends nothing.
 *
 * Each search's likes are loaded and marked (`agentVisitNudgedAt`) together in their own transaction, after the notifier
 * returns: a new like of the same search joins the group, a failure leaves every match of the search unmarked for the
 * next run, and an agent without a channel is marked too so it can't clog the batch. A concurrent change fails the
 * reload or its `@Version` and skips that search alone ([ObjectOptimisticLockingFailureException]).
 */
@Service
class MatchInterestNudgeService(
    private val dao: MatchRepository,
    private val customerService: CustomerService,
    private val agentService: AgentService,
    private val notifier: MatchInterestNotifier,
    private val tx: TransactionTemplate,
    private val clock: Clock,
    @param:Value("\${ndopify.match.interest-nudge.delay-hours}") private val delayHours: Long,
    @param:Value("\${ndopify.match.interest-nudge.batch-size}") private val batchSize: Int,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(MatchInterestNudgeService::class.java)
        private const val HOUR_MILLIS = 60L * 60 * 1000
    }

    /** Returns the number of searches whose agent was reached. */
    fun nudgeDue(): Int {
        val now = Date(clock.millis())
        val mandateIds = dao.findInterestNudgeMandateIds(
            status = MatchStatus.ACCEPTED,
            before = Date(now.time - delayHours * HOUR_MILLIS),
            mandateStatus = MandateStatus.APPROVED,
            listingStatus = ListingStatus.PUBLISHED,
            page = PageRequest.of(0, batchSize),
        )
        return mandateIds.count { mandateId ->
            try {
                tx.execute { nudgeMandate(mandateId, now) } ?: false
            } catch (ex: ObjectOptimisticLockingFailureException) {
                LOGGER.info("Mandate#$mandateId - Changed while nudging its likes, left as is")
                false
            } catch (ex: Exception) {
                LOGGER.warn("Mandate#$mandateId - Unable to nudge its likes", ex)
                false
            }
        }
    }

    // In its own transaction: reloaded with every pending liked listing of the search, sent once, then all marked.
    private fun nudgeMandate(mandateId: Long, now: Date): Boolean {
        val matches = dao.findInterestNudgeByMandate(
            mandateId = mandateId,
            status = MatchStatus.ACCEPTED,
            mandateStatus = MandateStatus.APPROVED,
            listingStatus = ListingStatus.PUBLISHED,
        )
        if (matches.isEmpty()) {
            return false
        }

        val reached = notifier.send(
            matches,
            customerService.findById(matches.first().mandate.customerId),
            agentService.findById(matches.first().agentId),
        )
        // Marked even when unreachable: no channel to retry, and leaving them null would keep the search at the front
        matches.forEach { dao.save(it.copy(agentVisitNudgedAt = now, modifiedAt = now)) }
        return reached
    }
}

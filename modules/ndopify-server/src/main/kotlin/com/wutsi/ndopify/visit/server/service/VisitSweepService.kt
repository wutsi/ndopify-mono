package com.wutsi.ndopify.visit.server.service

import com.wutsi.ndopify.util.jpa.OffsetLimitPageRequest
import com.wutsi.ndopify.visit.dto.VisitNoShowReason
import com.wutsi.ndopify.visit.dto.VisitParty
import com.wutsi.ndopify.visit.dto.VisitStatus
import com.wutsi.ndopify.visit.server.dao.VisitRepository
import com.wutsi.ndopify.visit.server.domain.VisitEntity
import com.wutsi.ndopify.visit.server.domain.VisitStatuses
import com.wutsi.ndopify.visit.server.event.VisitCancelledEvent
import com.wutsi.ndopify.visit.server.event.VisitExpiredEvent
import com.wutsi.ndopify.visit.server.event.VisitNoShowEvent
import com.wutsi.ndopify.visit.server.event.VisitReminderEvent
import org.slf4j.LoggerFactory
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.Sort
import org.springframework.orm.ObjectOptimisticLockingFailureException
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.time.Clock
import java.util.Date

/**
 * The visit sweeps: the visits a delay or an ended mandate makes moot. Called by `VisitJobs` (after `TenantContext`
 * is set) and by `VisitMandateEventListener`; each visit is written in its own transaction, so a visit changed
 * meanwhile is skipped and never overwritten.
 */
@Service
@EnableConfigurationProperties(VisitPolicyProperties::class)
class VisitSweepService(
    private val dao: VisitRepository,
    private val eventPublisher: ApplicationEventPublisher,
    private val tx: TransactionTemplate,
    private val clock: Clock,
    private val policy: VisitPolicyProperties,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(VisitSweepService::class.java)
    }

    /**
     * Expires the REQUESTED visits at least [VisitPolicyProperties.expireAfter] old **and** whose requested slot passed,
     * each in its own transaction: a visit scheduled meanwhile fails on its `@Version` and is skipped. E-mails both
     * sides after commit. Returns how many expired.
     */
    fun expireDue(): Int {
        val now = clock.millis()
        val due = dao.findByStatusAndCreatedAtBeforeAndRequestedAtBefore(
            VisitStatus.REQUESTED,
            Date(now - policy.expireAfter.toMillis()),
            Date(now),
        )
        return due.count { visit ->
            update(visit) { current ->
                val saved = dao.save(current.copy(status = VisitStatus.EXPIRED))
                eventPublisher.publishEvent(VisitExpiredEvent(visitId = saved.id!!, tenantId = saved.tenantId!!))
                saved
            }
        }
    }

    /**
     * Reminds both sides of the CONFIRMED visits starting within [VisitPolicyProperties.remindBefore] whose reminder
     * wasn't sent: `reminderSentAt` is set then, so a visit isn't reminded twice (nor one confirmed within that delay,
     * which was marked at confirmation). Each in its own transaction. Returns how many were reminded.
     */
    fun remindDue(): Int {
        val now = Date(clock.millis())
        val due = dao.findByStatusAndScheduledAtBetweenAndReminderSentAtIsNull(
            VisitStatus.CONFIRMED,
            now,
            Date(now.time + policy.remindBefore.toMillis()),
        )
        return due.count { visit ->
            update(visit) { current ->
                val saved = dao.save(current.copy(reminderSentAt = now))
                eventPublisher.publishEvent(VisitReminderEvent(visitId = saved.id!!, tenantId = saved.tenantId!!))
                saved
            }
        }
    }

    /**
     * Marks NO_SHOW the CONFIRMED visits whose agent didn't check in within [VisitPolicyProperties.checkInAfter] of the
     * time, each in its own transaction. `noShowParty = AGENT`, so both sides are e-mailed. Returns how many were
     * marked.
     */
    fun markAgentNoShows(): Int {
        val before = Date(clock.millis() - policy.checkInAfter.toMillis())
        val due = dao.findByStatusAndScheduledAtBefore(VisitStatus.CONFIRMED, before)
        return due.count { visit ->
            update(visit) { current ->
                val saved = dao.save(
                    current.copy(
                        status = VisitStatus.NO_SHOW,
                        noShowParty = VisitParty.AGENT,
                        noShowReason = VisitNoShowReason.AGENT_ABSENT,
                    ),
                )
                eventPublisher.publishEvent(VisitNoShowEvent(visitId = saved.id!!, tenantId = saved.tenantId!!))
                saved
            }
        }
    }

    /**
     * The mandate ended (CLOSED or CANCELLED): its open visits and those on its listing become CANCELLED by the system,
     * with no reason copied from the mandate. A CHECKED_IN visit stays on; A closes it. Called by
     * `VisitMandateEventListener` after commit, each visit in its own transaction. Returns how many were cancelled.
     */
    fun cancelForEndedMandate(mandateId: Long): Int =
        cancel(dao.findOpenByMandateOrListingMandate(mandateId, VisitStatuses.OPEN_TO_CANCEL))

    /**
     * The catch-up sweep: the same cancellation for up to [limit] open visits whose search mandate, or whose listing's
     * mandate, already ended. Catches up on a cancellation the async listener missed (failed task, crash, mandate ended
     * before the listener existed), one transaction per visit. Returns how many were cancelled.
     */
    fun cancelEndedMandateVisits(limit: Int): Int =
        cancel(
            dao.findOpenByEndedMandate(
                VisitStatuses.OPEN_TO_CANCEL,
                VisitStatuses.ENDED_MANDATE_STATUSES,
                OffsetLimitPageRequest(0, limit, Sort.by(Sort.Direction.ASC, "id")),
            ),
        )

    // Runs [block] in its own transaction; a visit changed meanwhile is skipped, never overwritten
    private fun update(visit: VisitEntity, block: (VisitEntity) -> VisitEntity): Boolean =
        try {
            tx.execute { block(visit) }
            true
        } catch (ex: ObjectOptimisticLockingFailureException) {
            LOGGER.info("Visit#${visit.id} - Changed while processing, left as is")
            false
        } catch (ex: Exception) {
            LOGGER.warn("Visit#${visit.id} - Unable to process", ex)
            false
        }

    private fun cancel(visits: List<VisitEntity>): Int {
        val now = Date(clock.millis())
        return visits.count { visit ->
            update(visit) { current ->
                val saved = dao.save(
                    current.copy(
                        status = VisitStatus.CANCELLED,
                        cancelledBy = VisitParty.SYSTEM,
                        cancelledAt = now,
                        cancellationReason = null,
                    ),
                )
                eventPublisher.publishEvent(VisitCancelledEvent(visitId = saved.id!!, tenantId = saved.tenantId!!))
                saved
            }
        }
    }
}

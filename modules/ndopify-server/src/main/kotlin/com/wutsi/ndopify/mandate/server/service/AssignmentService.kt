package com.wutsi.ndopify.mandate.server.service

import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.customer.server.service.CustomerService
import com.wutsi.ndopify.error.dto.Error
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.ForbiddenException
import com.wutsi.ndopify.error.server.exception.NotFoundException
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.dto.SearchAssignmentRequest
import com.wutsi.ndopify.mandate.server.dao.AssignmentRepository
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.mandate.server.domain.AssignmentEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.event.AssignmentAcceptedEvent
import com.wutsi.ndopify.mandate.server.event.AssignmentClosedEvent
import com.wutsi.ndopify.mandate.server.mail.MandateAssignedMailet
import com.wutsi.ndopify.platform.tenant.TenantContext
import com.wutsi.ndopify.util.jpa.OffsetLimitPageRequest
import jakarta.persistence.criteria.Predicate
import jakarta.transaction.Transactional
import org.slf4j.LoggerFactory
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification
import org.springframework.stereotype.Service
import java.time.Clock
import java.util.Date

@Service
class AssignmentService(
    private val dao: AssignmentRepository,
    private val mandateDao: MandateRepository,
    private val agentService: AgentService,
    private val customerService: CustomerService,
    private val accessService: AssignmentAccessService,
    private val eventPublisher: ApplicationEventPublisher,
    private val clock: Clock,
    private val mailet: MandateAssignedMailet,
    private val assignmentNotifier: AssignmentNotifier,
    private val dispatcher: MandateDispatcher,
    private val log: AssignmentLog,
) {
    companion object {
        private val LOGGER = LoggerFactory.getLogger(AssignmentService::class.java)
        const val BATCH_SIZE = 100
    }

    fun findById(id: Long): AssignmentEntity {
        return dao.findById(id).orElse(null)
            ?: throw NotFoundException(error = Error(code = ErrorCode.ASSIGNMENT_NOT_FOUND))
    }

    /** Newest first: an agent's inbox shows its latest assignments on top. */
    fun search(request: SearchAssignmentRequest): List<AssignmentEntity> {
        val spec = Specification<AssignmentEntity> { root, _, cb ->
            val predicates = mutableListOf<Predicate>()

            if (request.ids.isNotEmpty()) {
                predicates.add(root.get<Long>("id").`in`(request.ids))
            }
            if (request.agentIds.isNotEmpty()) {
                predicates.add(root.get<Long>("agentId").`in`(request.agentIds))
            }
            if (request.mandateIds.isNotEmpty()) {
                predicates.add(root.get<MandateEntity>("mandate").get<Long>("id").`in`(request.mandateIds))
            }
            if (request.statuses.isNotEmpty()) {
                predicates.add(root.get<Any>("status").`in`(request.statuses))
            }

            cb.and(*predicates.toTypedArray())
        }

        val sort = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))
        return dao.findAll(spec, OffsetLimitPageRequest(request.offset, request.limit, sort)).content
    }

    @Transactional
    fun accept(id: Long): AssignmentEntity {
        findById(id) // 404 before 401 / 403, then 409 (see findPendingForAgent)
        return acceptForAgent(accessService.callerAgentId(), id, AnswerChannel.API)
    }

    /**
     * Accepts an assignment on behalf of its agent. Takes the agent id because its caller has no JWT (the Telegram bot):
     * [accept] is the API's entry point and answers 401 / 403 through `CallerService`.
     *
     * 404 `ASSIGNMENT_NOT_FOUND` → 403 `ASSIGNMENT_ACCESS_DENIED` for another agent's assignment → 409
     * `ASSIGNMENT_NOT_PENDING` once it is no longer PENDING or past its TTL, or its mandate is no longer
     * PENDING_ASSIGNMENT.
     *
     * A 409 logs `ANSWER_REFUSED` with its reason (`LATE`, `ALREADY_<status>` or `MANDATE_<status>`); a 403 logs
     * nothing about the assignment. Once saved, logs `ACCEPTED` (with the [channel] the agent answered from and how fast)
     * and the mandate's `ASSIGNED` (how many assignments it took).
     */
    @Transactional
    fun acceptForAgent(agentId: Long, id: Long, channel: AnswerChannel): AssignmentEntity {
        val assignment = findPendingForAgent(id, agentId)
        if (assignment.mandate.status != MandateStatus.PENDING_ASSIGNMENT) {
            // Ex: cancelled meanwhile. Accepting would revive it
            logRefused(assignment, "MANDATE_${assignment.mandate.status}")
            throw ConflictException(error = Error(code = ErrorCode.ASSIGNMENT_NOT_PENDING))
        }
        val now = Date(clock.millis())
        mandateDao.save(
            assignment.mandate.copy(
                agentId = assignment.agentId,
                status = MandateStatus.ASSIGNED,
                modifiedAt = now,
            )
        )
        val accepted = dao.save(assignment.copy(status = AssignmentStatus.ACCEPTED, modifiedAt = now))
        logAnswer(accepted, "ACCEPTED", channel, now)
        logAssigned(accepted, now)

        // The customer is told who its agent is, after commit, by a listener of this event
        eventPublisher.publishEvent(
            AssignmentAcceptedEvent(assignmentId = accepted.id!!, tenantId = TenantContext.get()!!)
        )
        return accepted
    }

    /**
     * E-mails the customer the agent its mandate is assigned to. Called by `AssignmentEventListener` on its own
     * thread, with `TenantContext` set: the transaction gives the mailet a session to load the parties.
     */
    @Transactional
    fun sendAssignedEmail(id: Long) {
        val assignment = findById(id)
        if (assignment.status != AssignmentStatus.ACCEPTED) {
            log.debug(assignment, "NOTIFY_SKIPPED", mapOf("status" to assignment.status))
            return
        }

        val mandate = assignment.mandate
        mailet.send(
            mandate = mandate,
            customer = customerService.findById(mandate.customerId),
            agent = agentService.findById(assignment.agentId),
        )
    }

    @Transactional
    fun decline(id: Long): AssignmentEntity {
        findById(id) // 404 before 401 / 403, then 409 (see findPendingForAgent)
        return declineForAgent(accessService.callerAgentId(), id, AnswerChannel.API)
    }

    /**
     * Declines an assignment on behalf of its agent, and re-dispatches its mandate after commit. Takes the agent id because
     * its caller has no JWT (the Telegram bot); [decline] is the API's entry point. Same errors as
     * [acceptForAgent]. Once saved, logs `DECLINED` with the [channel] the agent answered from and how fast.
     */
    @Transactional
    fun declineForAgent(agentId: Long, id: Long, channel: AnswerChannel): AssignmentEntity =
        close(findPendingForAgent(id, agentId), AssignmentStatus.DECLINED, channel)

    /**
     * Expires a PENDING assignment now, even before its TTL; its mandate is re-dispatched after commit. Logs `EXPIRED`
     * (`overdue_minutes=0` when forced early), and adds it to the request's logger.
     */
    @Transactional
    fun expire(id: Long): AssignmentEntity =
        close(ensurePending(findById(id), ignoreTtl = true), AssignmentStatus.EXPIRED)

    /**
     * Expires the PENDING assignments past their TTL; their mandates are re-dispatched after commit. Not @Transactional:
     * each save commits on its own, so one failing assignment doesn't roll back the others. Each assignment logs its own
     * `EXPIRED` line, but adds nothing to the job's logger: `ASSIGN_EXPIRE_SUMMARY` sums the batch up.
     */
    fun expireDue(): Int {
        val now = Date(clock.millis())
        val due = dao.findByStatusAndExpiresAtBefore(AssignmentStatus.PENDING, now, PageRequest.of(0, BATCH_SIZE))
        var expired = 0
        var failed = 0
        due.forEach { assignment ->
            try {
                close(assignment, AssignmentStatus.EXPIRED, kv = false)
                expired++
            } catch (ex: Exception) {
                failed++
                LOGGER.warn("Unable to expire Assignment#${assignment.id}", ex)
            }
        }
        LOGGER.info(">>> ASSIGN_EXPIRE_SUMMARY due=${due.size} expired=$expired failed=$failed")
        return expired
    }

    /**
     * Dispatches the mandates waiting for an agent without a PENDING assignment: came at night, had no candidate, or their
     * re-dispatch failed. Not @Transactional: each [MandateDispatcher.dispatch] runs (and commits) in its own
     * transaction, so one failing mandate doesn't roll back the others.
     * Known limit: the oldest [BATCH_SIZE] are taken each run; if more have no candidate, they fill every run (until
     * they go MANUAL_ASSIGNMENT) and newer ones wait. Fine at today's volume; a `lastDispatchedAt` fixes it later.
     */
    fun dispatchPending(): Int {
        val ids = mandateDao.findIdsWithoutAssignment(
            MandateStatus.PENDING_ASSIGNMENT,
            AssignmentStatus.PENDING,
            PageRequest.of(0, BATCH_SIZE),
        )
        var offered = 0
        val skipped = mutableMapOf<DispatchReason, Int>()
        var failed = 0
        ids.forEach { id ->
            try {
                when (val result = dispatcher.dispatchResult(id)) {
                    is DispatchResult.Offered -> offered++
                    is DispatchResult.Skipped -> skipped.merge(result.reason, 1, Int::plus)
                }
            } catch (ex: Exception) {
                failed++
                LOGGER.warn("Unable to dispatch Mandate#$id", ex)
            }
        }
        LOGGER.info(">>> ASSIGN_BATCH attempted=${ids.size} offered=$offered skipped=$skipped failed=$failed")
        return offered
    }

    /**
     * Notifies the agent the mandate it's offered, over Telegram or by e-mail (`AssignmentNotifier`). Called by
     * `AssignmentEventListener` on its own thread, with `TenantContext` set: the transaction gives the mailet a
     * session to load the parties.
     */
    @Transactional
    fun sendAssignmentNotification(id: Long) {
        val assignment = findById(id)
        if (assignment.status != AssignmentStatus.PENDING) {
            // Already answered or expired: nothing to offer anymore
            log.debug(assignment, "NOTIFY_SKIPPED", mapOf("status" to assignment.status))
            return
        }
        assignmentNotifier.send(assignment, agentService.findById(assignment.agentId))
    }

    // DECLINED or EXPIRED. The mandate is offered to the next agent AFTER COMMIT (AssignmentEventListener): a failing
    // re-dispatch never fails, nor rolls back, the decline / expiry. MandateJobs.dispatch catches any it missed
    private fun close(
        assignment: AssignmentEntity,
        status: AssignmentStatus,
        channel: AnswerChannel? = null,
        kv: Boolean = true,
    ): AssignmentEntity {
        val now = Date(clock.millis())
        val closed = dao.save(assignment.copy(status = status, modifiedAt = now))
        if (status == AssignmentStatus.DECLINED) {
            logAnswer(closed, "DECLINED", channel, now)
        } else {
            logExpired(closed, now, kv)
        }
        eventPublisher.publishEvent(
            AssignmentClosedEvent(
                assignmentId = closed.id!!,
                mandateId = closed.mandate.id!!,
                tenantId = TenantContext.get()!!,
                status = status,
            )
        )
        return closed
    }

    // ACCEPTED / DECLINED. The request's logger has no assignment field yet: they're added once, here
    private fun logAnswer(assignment: AssignmentEntity, event: String, channel: AnswerChannel?, now: Date) {
        log.context(assignment)
        log.info(
            assignment,
            event,
            mapOf(
                "agent_id" to assignment.agentId,
                "channel" to channel?.logValue,
                "attempt" to dao.countByMandateAndIdLessThanEqual(assignment.mandate, assignment.id!!),
                "score" to assignment.score.takeIf { assignment.status == AssignmentStatus.ACCEPTED },
                "response_minutes" to AssignmentLog.minutesSince(assignment.createdAt, now),
            ),
        )
    }

    // After the save, so agent_expired_on_mandate counts this assignment too
    private fun logExpired(expired: AssignmentEntity, now: Date, kv: Boolean) {
        if (kv) {
            log.context(expired)
        }
        log.info(
            expired,
            "EXPIRED",
            mapOf(
                "agent_id" to expired.agentId,
                "attempt" to dao.countByMandateAndIdLessThanEqual(expired.mandate, expired.id!!),
                "overdue_minutes" to AssignmentLog.minutesSince(expired.expiresAt, now),
                "agent_expired_on_mandate" to
                    dao.countByMandateAndAgentIdAndStatus(expired.mandate, expired.agentId, AssignmentStatus.EXPIRED),
            ),
            kv = kv,
        )
    }

    // After the ACCEPTED save, so its counts are the mandate's final ones. agent_id is already in the KV (ACCEPTED)
    private fun logAssigned(accepted: AssignmentEntity, now: Date) {
        val mandate = accepted.mandate
        log.infoMandate(
            mandate,
            "ASSIGNED",
            mapOf(
                "agent_id" to accepted.agentId,
                "offers" to dao.countByMandate(mandate),
                "declined" to dao.countByMandateAndStatus(mandate, AssignmentStatus.DECLINED),
                "expired" to dao.countByMandateAndStatus(mandate, AssignmentStatus.EXPIRED),
                "time_to_assign_minutes" to AssignmentLog.minutesSince(mandate.createdAt, now),
            ),
            kvExcept = setOf("agent_id"),
        )
    }

    // 404 → 403 → 409: someone else's assignment is refused before its status is revealed, and before anything about it
    // is logged. Only an answer's 409 logs ANSWER_REFUSED
    private fun findPendingForAgent(id: Long, agentId: Long): AssignmentEntity {
        val assignment = findById(id)
        if (assignment.agentId != agentId) {
            throw ForbiddenException(error = Error(code = ErrorCode.ASSIGNMENT_ACCESS_DENIED))
        }
        notPendingReason(assignment, ignoreTtl = false)?.let { reason ->
            logRefused(assignment, reason)
            throw ConflictException(error = Error(code = ErrorCode.ASSIGNMENT_NOT_PENDING))
        }
        return assignment
    }

    private fun ensurePending(assignment: AssignmentEntity, ignoreTtl: Boolean = false): AssignmentEntity {
        if (notPendingReason(assignment, ignoreTtl) != null) {
            throw ConflictException(error = Error(code = ErrorCode.ASSIGNMENT_NOT_PENDING))
        }
        return assignment
    }

    // ALREADY_<status> wins over LATE. Accepted / declined late (after the TTL) counts as expired, even if the
    // expiry job didn't run yet
    private fun notPendingReason(assignment: AssignmentEntity, ignoreTtl: Boolean): String? = when {
        assignment.status != AssignmentStatus.PENDING -> "ALREADY_${assignment.status}"
        !ignoreTtl && assignment.expiresAt.before(Date(clock.millis())) -> "LATE"
        else -> null
    }

    private fun logRefused(assignment: AssignmentEntity, reason: String) {
        log.info(assignment, "ANSWER_REFUSED", mapOf("agent_id" to assignment.agentId, "reason" to reason))
    }
}

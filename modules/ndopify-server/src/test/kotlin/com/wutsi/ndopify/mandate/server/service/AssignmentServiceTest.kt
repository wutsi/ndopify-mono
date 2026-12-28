package com.wutsi.ndopify.mandate.server.service

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.eq
import com.nhaarman.mockitokotlin2.inOrder
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.agent.server.domain.AgentEntity
import com.wutsi.ndopify.agent.server.service.AgentService
import com.wutsi.ndopify.error.dto.ErrorCode
import com.wutsi.ndopify.error.server.exception.ConflictException
import com.wutsi.ndopify.error.server.exception.ForbiddenException
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.mandate.dto.MandateStatus
import com.wutsi.ndopify.mandate.server.dao.AssignmentRepository
import com.wutsi.ndopify.mandate.server.dao.MandateRepository
import com.wutsi.ndopify.mandate.server.domain.AssignmentEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.mandate.server.event.AssignmentAcceptedEvent
import com.wutsi.ndopify.mandate.server.event.AssignmentClosedEvent
import com.wutsi.ndopify.platform.logger.DefaultKVLogger
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.mockito.Mockito.verifyNoInteractions
import org.slf4j.LoggerFactory
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.PageRequest
import java.time.Clock
import java.util.Date
import java.util.Optional
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** The batch methods behind `MandateJobs`, which no endpoint exposes. */
class AssignmentServiceTest {
    private val dao = mock<AssignmentRepository>()
    private val mandateDao = mock<MandateRepository>()
    private val eventPublisher = mock<ApplicationEventPublisher>()
    private val clock = mock<Clock>()
    private val dispatcher = mock<MandateDispatcher>()
    private val agentService = mock<AgentService>()
    private val assignmentNotifier = mock<AssignmentNotifier>()
    private val kvLogger = DefaultKVLogger()
    private val service = AssignmentService(
        dao = dao,
        mandateDao = mandateDao,
        agentService = agentService,
        customerService = mock(),
        accessService = mock(),
        eventPublisher = eventPublisher,
        clock = clock,
        mailet = mock(),
        assignmentNotifier = assignmentNotifier,
        dispatcher = dispatcher,
        log = AssignmentLog(kvLogger),
    )

    private val now = 1_800_000_000_000L

    private fun offer(id: Long, mandateId: Long) = AssignmentEntity(
        id = id,
        mandate = MandateEntity(id = mandateId, status = MandateStatus.PENDING_ASSIGNMENT),
        agentId = 20L,
        status = AssignmentStatus.PENDING,
        expiresAt = Date(now + 60_000),
    )

    private val minute = 60_000L

    // Offered 7 min 59 s ago, on a mandate created 95 min ago: its 2nd assignment, after a decline
    private fun answerable() = offer(1, 10).copy(
        mandate = MandateEntity(id = 10L, status = MandateStatus.PENDING_ASSIGNMENT, createdAt = Date(now - 95 * minute)),
        score = 0.75,
        createdAt = Date(now - 479_000),
    ).also {
        doReturn(Optional.of(it)).whenever(dao).findById(1L)
        doReturn(2L).whenever(dao).countByMandateAndIdLessThanEqual(any(), eq(1L))
        doReturn(2L).whenever(dao).countByMandate(any())
        doReturn(1L).whenever(dao).countByMandateAndStatus(any(), eq(AssignmentStatus.DECLINED))
        doReturn(0L).whenever(dao).countByMandateAndStatus(any(), eq(AssignmentStatus.EXPIRED))
    }

    private fun captureLog(level: Level = Level.INFO, block: () -> Unit): List<String> {
        val logger = LoggerFactory.getLogger(AssignmentLog::class.java) as Logger
        val previous = logger.level
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.level = level
        logger.addAppender(appender)
        try {
            block()
        } finally {
            logger.detachAppender(appender)
            logger.level = previous
        }
        return appender.list.map { it.formattedMessage }
    }

    private fun offered(id: Long, mandateId: Long) = DispatchResult.Offered(
        assignment = offer(id, mandateId),
        diagnostics = DispatchDiagnostics(candidateCount = 1, excluded = emptyMap(), eligible = emptyList()),
    )

    @BeforeTest
    fun setUp() {
        TenantContext.set(1L)
        doReturn(now).whenever(clock).millis()
        doAnswer { it.getArgument<AssignmentEntity>(0) }.whenever(dao).save(any())
    }

    @AfterTest
    fun tearDown() {
        TenantContext.remove()
    }

    // --- expireDue

    @Test
    fun `expireDue - the assignments past their TTL are expired, and their mandate re-dispatched`() {
        doReturn(listOf(offer(1, 10), offer(2, 20)))
            .whenever(dao).findByStatusAndExpiresAtBefore(eq(AssignmentStatus.PENDING), eq(Date(now)), any())

        assertEquals(2, service.expireDue())

        val saved = argumentCaptor<AssignmentEntity>()
        verify(dao, org.mockito.Mockito.times(2)).save(saved.capture())
        assertEquals(listOf(AssignmentStatus.EXPIRED, AssignmentStatus.EXPIRED), saved.allValues.map { it.status })
        assertEquals(listOf(now, now), saved.allValues.map { it.modifiedAt.time })
        verify(eventPublisher).publishEvent(AssignmentClosedEvent(assignmentId = 1, mandateId = 10, tenantId = 1, status = AssignmentStatus.EXPIRED))
        verify(eventPublisher).publishEvent(AssignmentClosedEvent(assignmentId = 2, mandateId = 20, tenantId = 1, status = AssignmentStatus.EXPIRED))
    }

    @Test
    fun `expireDue - a failing assignment doesn't stop the others`() {
        doReturn(listOf(offer(1, 10), offer(2, 20)))
            .whenever(dao).findByStatusAndExpiresAtBefore(any(), any(), any())
        doThrow(IllegalStateException("boom")).doAnswer { it.getArgument<AssignmentEntity>(0) }
            .whenever(dao).save(any())

        assertEquals(1, service.expireDue())

        verify(eventPublisher).publishEvent(AssignmentClosedEvent(assignmentId = 2, mandateId = 20, tenantId = 1, status = AssignmentStatus.EXPIRED))
    }

    @Test
    fun `expireDue - a batch at a time`() {
        doReturn(emptyList<AssignmentEntity>()).whenever(dao).findByStatusAndExpiresAtBefore(any(), any(), any())

        assertEquals(0, service.expireDue())

        verify(dao).findByStatusAndExpiresAtBefore(
            AssignmentStatus.PENDING,
            Date(now),
            PageRequest.of(0, AssignmentService.BATCH_SIZE),
        )
    }

    @Test
    fun `expireDue - logs EXPIRED per assignment with overdue_minutes and agent_expired_on_mandate`() {
        val first = offer(1, 10).copy(expiresAt = Date(now - 12 * minute))
        val second = offer(2, 20).copy(expiresAt = Date(now - 3 * minute))
        doReturn(listOf(first, second)).whenever(dao).findByStatusAndExpiresAtBefore(any(), any(), any())
        doReturn(1L).whenever(dao).countByMandateAndIdLessThanEqual(any(), eq(1L))
        doReturn(3L).whenever(dao).countByMandateAndIdLessThanEqual(any(), eq(2L))
        doReturn(2L).whenever(dao).countByMandateAndAgentIdAndStatus(any(), eq(20L), eq(AssignmentStatus.EXPIRED))

        val lines = captureLog { service.expireDue() }

        assertEquals(
            listOf(
                ">>> Mandate#10 Assignment#1 - EXPIRED agent_id=20 attempt=1 overdue_minutes=12 agent_expired_on_mandate=2",
                ">>> Mandate#20 Assignment#2 - EXPIRED agent_id=20 attempt=3 overdue_minutes=3 agent_expired_on_mandate=2",
            ),
            lines.filter { "- EXPIRED " in it },
        )
        // Counted after the save, so the assignment just expired is included
        val order = inOrder(dao)
        order.verify(dao).save(any())
        order.verify(dao).countByMandateAndAgentIdAndStatus(any(), eq(20L), eq(AssignmentStatus.EXPIRED))
        assertEquals("", kvLogger.toString())
    }

    @Test
    fun `expireDue - the summary line is unchanged`() {
        doReturn(listOf(offer(1, 10))).whenever(dao).findByStatusAndExpiresAtBefore(any(), any(), any())
        val logger = LoggerFactory.getLogger(AssignmentService::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try {
            service.expireDue()
        } finally {
            logger.detachAppender(appender)
        }

        assertEquals(
            listOf(">>> ASSIGN_EXPIRE_SUMMARY due=1 expired=1 failed=0"),
            appender.list.map { it.formattedMessage },
        )
    }

    @Test
    fun `expireDue - a failing expiry logs no EXPIRED line`() {
        doReturn(listOf(offer(1, 10))).whenever(dao).findByStatusAndExpiresAtBefore(any(), any(), any())
        doThrow(IllegalStateException("boom")).whenever(dao).save(any())

        val lines = captureLog { service.expireDue() }

        assertEquals(emptyList(), lines)
    }

    @Test
    fun `forced expiry before the TTL logs overdue_minutes=0`() {
        doReturn(Optional.of(offer(1, 10))).whenever(dao).findById(1L) // expires in a minute
        doReturn(1L).whenever(dao).countByMandateAndIdLessThanEqual(any(), eq(1L))
        doReturn(1L).whenever(dao).countByMandateAndAgentIdAndStatus(any(), eq(20L), eq(AssignmentStatus.EXPIRED))

        val lines = captureLog { service.expire(1L) }

        assertEquals(
            listOf(">>> Mandate#10 Assignment#1 - EXPIRED agent_id=20 attempt=1 overdue_minutes=0 agent_expired_on_mandate=1"),
            lines,
        )
        val kv = kvLogger.toString()
        listOf(
            "assignment_id=1",
            "mandate_id=10",
            "assignment_status=EXPIRED",
            "overdue_minutes=0",
            "agent_expired_on_mandate=1",
        ).forEach { assertTrue(kv.contains(it), kv) }
    }

    // --- sendAssignmentNotification

    @Test
    fun `sendAssignmentNotification - a pending assignment goes to the notifier`() {
        val assignment = offer(1, 10)
        val agent = AgentEntity(id = 20L)
        doReturn(Optional.of(assignment)).whenever(dao).findById(1L)
        doReturn(agent).whenever(agentService).findById(20L)

        service.sendAssignmentNotification(1L)

        verify(assignmentNotifier).send(assignment, agent)
    }

    @Test
    fun `sendAssignmentNotification - a closed assignment is not notified`() {
        doReturn(Optional.of(offer(1, 10).copy(status = AssignmentStatus.EXPIRED))).whenever(dao).findById(1L)

        service.sendAssignmentNotification(1L)

        verifyNoInteractions(assignmentNotifier)
    }

    @Test
    fun `sendAssignmentNotification - a non-pending assignment logs NOTIFY_SKIPPED at DEBUG`() {
        doReturn(Optional.of(offer(1, 10).copy(status = AssignmentStatus.ACCEPTED))).whenever(dao).findById(1L)

        val lines = captureLog(Level.DEBUG) { service.sendAssignmentNotification(1L) }

        assertEquals(listOf(">>> Mandate#10 Assignment#1 - NOTIFY_SKIPPED status=ACCEPTED"), lines)
        assertEquals("", kvLogger.toString())
    }

    // --- sendAssignedEmail

    @Test
    fun `sendAssignedEmail - a non-accepted assignment logs NOTIFY_SKIPPED at DEBUG`() {
        doReturn(Optional.of(offer(1, 10).copy(status = AssignmentStatus.DECLINED))).whenever(dao).findById(1L)

        val lines = captureLog(Level.DEBUG) { service.sendAssignedEmail(1L) }

        assertEquals(listOf(">>> Mandate#10 Assignment#1 - NOTIFY_SKIPPED status=DECLINED"), lines)
        assertEquals("", kvLogger.toString())
    }

    // --- acceptForAgent / declineForAgent (the Telegram path: no JWT)

    @Test
    fun `acceptForAgent - accepts the assignment of that agent`() {
        doReturn(Optional.of(offer(1, 10))).whenever(dao).findById(1L)

        val accepted = service.acceptForAgent(agentId = 20L, id = 1L, channel = AnswerChannel.TELEGRAM)

        assertEquals(AssignmentStatus.ACCEPTED, accepted.status)
        verify(eventPublisher).publishEvent(AssignmentAcceptedEvent(assignmentId = 1L, tenantId = 1L))
    }

    @Test
    fun `acceptForAgent - another agent's assignment is forbidden, before the status`() {
        doReturn(Optional.of(offer(1, 10).copy(status = AssignmentStatus.ACCEPTED))).whenever(dao).findById(1L)

        val ex = assertFailsWith<ForbiddenException> { service.acceptForAgent(agentId = 30L, id = 1L, channel = AnswerChannel.TELEGRAM) }

        assertEquals(ErrorCode.ASSIGNMENT_ACCESS_DENIED, ex.error.code)
        verify(dao, never()).save(any())
    }

    @Test
    fun `acceptForAgent - an assignment past its TTL is not pending`() {
        doReturn(Optional.of(offer(1, 10).copy(expiresAt = Date(now - 1)))).whenever(dao).findById(1L)

        val ex = assertFailsWith<ConflictException> { service.acceptForAgent(agentId = 20L, id = 1L, channel = AnswerChannel.TELEGRAM) }

        assertEquals(ErrorCode.ASSIGNMENT_NOT_PENDING, ex.error.code)
    }

    @Test
    fun `declineForAgent - declines the assignment of that agent`() {
        doReturn(Optional.of(offer(1, 10))).whenever(dao).findById(1L)

        val declined = service.declineForAgent(agentId = 20L, id = 1L, channel = AnswerChannel.API)

        assertEquals(AssignmentStatus.DECLINED, declined.status)
        verify(eventPublisher).publishEvent(AssignmentClosedEvent(assignmentId = 1L, mandateId = 10L, tenantId = 1L, status = AssignmentStatus.DECLINED))
    }

    @Test
    fun `acceptForAgent - logs ACCEPTED with channel, attempt, score and response_minutes`() {
        answerable()

        val lines = captureLog { service.acceptForAgent(agentId = 20L, id = 1L, channel = AnswerChannel.TELEGRAM) }

        assertTrue(
            ">>> Mandate#10 Assignment#1 - ACCEPTED agent_id=20 channel=telegram attempt=2 score=0.75 response_minutes=7" in lines,
            lines.toString(),
        )
        val kv = kvLogger.toString()
        listOf("assignment_id=1", "mandate_id=10", "agent_id=20", "assignment_status=ACCEPTED", "response_minutes=7")
            .forEach { assertTrue(kv.contains(it), kv) }
    }

    @Test
    fun `acceptForAgent - logs ASSIGNED with the mandate's assignment counts`() {
        answerable()

        val lines = captureLog { service.acceptForAgent(agentId = 20L, id = 1L, channel = AnswerChannel.API) }

        assertTrue(
            ">>> Mandate#10 - ASSIGNED agent_id=20 offers=2 declined=1 expired=0 time_to_assign_minutes=95" in lines,
            lines.toString(),
        )
        // agent_id once: ACCEPTED added it, ASSIGNED doesn't repeat it
        assertTrue(kvLogger.toString().startsWith("agent_id=20 assignment_id=1 "), kvLogger.toString())
        assertTrue(kvLogger.toString().contains("time_to_assign_minutes=95"), kvLogger.toString())
    }

    @Test
    fun `declineForAgent - logs DECLINED without score`() {
        answerable()

        val lines = captureLog { service.declineForAgent(agentId = 20L, id = 1L, channel = AnswerChannel.API) }

        assertEquals(
            listOf(">>> Mandate#10 Assignment#1 - DECLINED agent_id=20 channel=api attempt=2 response_minutes=7"),
            lines,
        )
        assertTrue(kvLogger.toString().contains("assignment_status=DECLINED"), kvLogger.toString())
    }

    // --- ANSWER_REFUSED

    @Test
    fun `an answer past the TTL logs ANSWER_REFUSED reason=LATE`() {
        doReturn(Optional.of(offer(1, 10).copy(expiresAt = Date(now - 1)))).whenever(dao).findById(1L)

        val lines = captureLog {
            val ex = assertFailsWith<ConflictException> {
                service.acceptForAgent(agentId = 20L, id = 1L, channel = AnswerChannel.API)
            }
            assertEquals(ErrorCode.ASSIGNMENT_NOT_PENDING, ex.error.code)
        }

        assertEquals(listOf(">>> Mandate#10 Assignment#1 - ANSWER_REFUSED agent_id=20 reason=LATE"), lines)
        assertEquals("agent_id=20 reason=LATE", kvLogger.toString())
    }

    @Test
    fun `an answer to a declined assignment logs reason=ALREADY_DECLINED, even past the TTL`() {
        doReturn(Optional.of(offer(1, 10).copy(status = AssignmentStatus.DECLINED, expiresAt = Date(now - 1))))
            .whenever(dao).findById(1L)

        val lines = captureLog {
            val ex = assertFailsWith<ConflictException> {
                service.declineForAgent(agentId = 20L, id = 1L, channel = AnswerChannel.TELEGRAM)
            }
            assertEquals(ErrorCode.ASSIGNMENT_NOT_PENDING, ex.error.code)
        }

        assertEquals(listOf(">>> Mandate#10 Assignment#1 - ANSWER_REFUSED agent_id=20 reason=ALREADY_DECLINED"), lines)
    }

    @Test
    fun `accepting an assignment whose mandate is cancelled logs reason=MANDATE_CANCELLED`() {
        val offer = offer(1, 10).copy(mandate = MandateEntity(id = 10L, status = MandateStatus.CANCELLED))
        doReturn(Optional.of(offer)).whenever(dao).findById(1L)

        val lines = captureLog {
            val ex = assertFailsWith<ConflictException> {
                service.acceptForAgent(agentId = 20L, id = 1L, channel = AnswerChannel.API)
            }
            assertEquals(ErrorCode.ASSIGNMENT_NOT_PENDING, ex.error.code)
        }

        assertEquals(listOf(">>> Mandate#10 Assignment#1 - ANSWER_REFUSED agent_id=20 reason=MANDATE_CANCELLED"), lines)
        verify(dao, never()).save(any())
    }

    @Test
    fun `another agent's assignment logs no ANSWER_REFUSED and no assignment field`() {
        doReturn(Optional.of(offer(1, 10).copy(status = AssignmentStatus.DECLINED))).whenever(dao).findById(1L)

        val lines = captureLog(Level.DEBUG) {
            assertFailsWith<ForbiddenException> {
                service.declineForAgent(agentId = 30L, id = 1L, channel = AnswerChannel.API)
            }
        }

        assertEquals(emptyList(), lines)
        assertEquals("", kvLogger.toString())
    }

    @Test
    fun `a forced expiry of a non-pending assignment logs no ANSWER_REFUSED`() {
        doReturn(Optional.of(offer(1, 10).copy(status = AssignmentStatus.ACCEPTED))).whenever(dao).findById(1L)

        val lines = captureLog { assertFailsWith<ConflictException> { service.expire(1L) } }

        assertEquals(emptyList(), lines)
        assertEquals("", kvLogger.toString())
    }

    // --- dispatchPending

    @Test
    fun `dispatchPending - the mandates waiting without an assignment are dispatched`() {
        doReturn(listOf(3L, 4L, 5L)).whenever(mandateDao).findIdsWithoutAssignment(any(), any(), any())
        doReturn(offered(30, 3)).whenever(dispatcher).dispatchResult(3L)
        doReturn(DispatchResult.Skipped(DispatchReason.NIGHT)).whenever(dispatcher).dispatchResult(4L)
        doReturn(offered(50, 5)).whenever(dispatcher).dispatchResult(5L)

        assertEquals(2, service.dispatchPending())

        verify(mandateDao).findIdsWithoutAssignment(
            MandateStatus.PENDING_ASSIGNMENT,
            AssignmentStatus.PENDING,
            PageRequest.of(0, AssignmentService.BATCH_SIZE),
        )
    }

    @Test
    fun `dispatchPending - a failing mandate doesn't stop the others`() {
        doReturn(listOf(3L, 4L)).whenever(mandateDao).findIdsWithoutAssignment(any(), any(), any())
        doThrow(IllegalStateException("boom")).whenever(dispatcher).dispatchResult(3L)
        doReturn(offered(40, 4)).whenever(dispatcher).dispatchResult(4L)

        assertEquals(1, service.dispatchPending())

        verify(dispatcher).dispatchResult(4L)
    }

    @Test
    fun `dispatchPending - the mandates without an assignment are not counted`() {
        doReturn(listOf(3L, 4L)).whenever(mandateDao).findIdsWithoutAssignment(any(), any(), any())
        doReturn(DispatchResult.Skipped(DispatchReason.NIGHT)).whenever(dispatcher).dispatchResult(3L)
        doReturn(DispatchResult.Skipped(DispatchReason.NO_CANDIDATE)).whenever(dispatcher).dispatchResult(4L)

        assertEquals(0, service.dispatchPending())
    }
}

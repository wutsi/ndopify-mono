package com.wutsi.ndopify.mandate.server.event

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.mandate.server.domain.AssignmentEntity
import com.wutsi.ndopify.mandate.server.service.AssignmentService
import com.wutsi.ndopify.mandate.server.service.MandateDispatcher
import com.wutsi.ndopify.platform.logger.DefaultKVLogger
import com.wutsi.ndopify.platform.logger.KVLoggerThreadLocal
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.slf4j.LoggerFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AssignmentEventListenerTest {
    private val service = mock<AssignmentService>()
    private val dispatcher = mock<MandateDispatcher>()
    private val listener = AssignmentEventListener(service, dispatcher)

    private var tenantId: Long? = null

    private fun assertThreadCleaned() {
        assertNull(TenantContext.get()) // Removed: the executor threads are reused
        assertNull(KVLoggerThreadLocal.get())
    }

    // --- Closed (decline, expiry)

    @Test
    fun `closed - the mandate is dispatched, in its tenant`() {
        doAnswer {
            tenantId = TenantContext.get()
            AssignmentEntity(id = 2L)
        }.whenever(dispatcher).dispatch(10L)

        listener.onAssignmentClosed(AssignmentClosedEvent(assignmentId = 1L, mandateId = 10L, tenantId = 7L, status = AssignmentStatus.DECLINED))

        verify(dispatcher).dispatch(10L)
        assertEquals(7L, tenantId)
        assertThreadCleaned()
    }

    @Test
    fun `closed - a failing dispatch is only logged`() {
        doThrow(IllegalStateException("boom")).whenever(dispatcher).dispatch(10L)

        listener.onAssignmentClosed(AssignmentClosedEvent(assignmentId = 1L, mandateId = 10L, tenantId = 7L, status = AssignmentStatus.DECLINED))

        assertThreadCleaned()
    }

    @Test
    fun `closed - a declined assignment's re-dispatch logs closed_status next to new_assignment_id`() {
        doReturn(AssignmentEntity(id = 2L)).whenever(dispatcher).dispatch(10L)

        val line = captureKVLine {
            listener.onAssignmentClosed(
                AssignmentClosedEvent(assignmentId = 1L, mandateId = 10L, tenantId = 7L, status = AssignmentStatus.DECLINED)
            )
        }

        assertTrue(line.contains("closed_status=DECLINED"), line)
        assertTrue(line.contains("new_assignment_id=2"), line)
    }

    @Test
    fun `closed - an expired assignment's re-dispatch logs closed_status=EXPIRED`() {
        doReturn(AssignmentEntity(id = 2L)).whenever(dispatcher).dispatch(10L)

        val line = captureKVLine {
            listener.onAssignmentClosed(
                AssignmentClosedEvent(assignmentId = 1L, mandateId = 10L, tenantId = 7L, status = AssignmentStatus.EXPIRED)
            )
        }

        assertTrue(line.contains("closed_status=EXPIRED"), line)
        assertTrue(line.contains("new_assignment_id=2"), line)
    }

    private fun captureKVLine(block: () -> Unit): String {
        val logger = LoggerFactory.getLogger(DefaultKVLogger::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try {
            block()
        } finally {
            logger.detachAppender(appender)
        }
        return appender.list.single().formattedMessage
    }

    // --- Created: assignment notification

    @Test
    fun `created - the agent is notified, in its tenant`() {
        doAnswer {
            tenantId = TenantContext.get()
            Unit
        }.whenever(service).sendAssignmentNotification(1L)

        listener.onAssignmentCreated(AssignmentCreatedEvent(assignmentId = 1L, tenantId = 7L))

        verify(service).sendAssignmentNotification(1L)
        assertEquals(7L, tenantId)
        assertThreadCleaned()
    }

    @Test
    fun `created - a failing notification is only logged`() {
        doThrow(IllegalStateException("boom")).whenever(service).sendAssignmentNotification(1L)

        listener.onAssignmentCreated(AssignmentCreatedEvent(assignmentId = 1L, tenantId = 7L))

        assertThreadCleaned()
    }

    // --- Accepted: e-mail to the customer

    @Test
    fun `accepted - the customer is e-mailed, in its tenant`() {
        doAnswer {
            tenantId = TenantContext.get()
            Unit
        }.whenever(service).sendAssignedEmail(1L)

        listener.onAssignmentAccepted(AssignmentAcceptedEvent(assignmentId = 1L, tenantId = 7L))

        verify(service).sendAssignedEmail(1L)
        assertEquals(7L, tenantId)
        assertThreadCleaned()
    }

    @Test
    fun `accepted - a failing e-mail is only logged`() {
        doThrow(IllegalStateException("boom")).whenever(service).sendAssignedEmail(1L)

        listener.onAssignmentAccepted(AssignmentAcceptedEvent(assignmentId = 1L, tenantId = 7L))

        assertThreadCleaned()
    }
}

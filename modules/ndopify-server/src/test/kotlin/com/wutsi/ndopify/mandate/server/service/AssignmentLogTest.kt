package com.wutsi.ndopify.mandate.server.service

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.wutsi.ndopify.mandate.dto.AssignmentStatus
import com.wutsi.ndopify.mandate.server.domain.AssignmentEntity
import com.wutsi.ndopify.mandate.server.domain.MandateEntity
import com.wutsi.ndopify.platform.logger.DefaultKVLogger
import org.slf4j.LoggerFactory
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals

class AssignmentLogTest {
    private val kvLogger = DefaultKVLogger()
    private val log = AssignmentLog(kvLogger)

    private val mandate = MandateEntity(id = 10L)
    private val assignment = AssignmentEntity(id = 1L, mandate = mandate, agentId = 20L, status = AssignmentStatus.ACCEPTED)

    @Test
    fun `info writes the dispatcher format and copies the fields to the KVLogger`() {
        val events = capture { log.info(assignment, "ACCEPTED", mapOf("agent_id" to 20L, "channel" to "api")) }

        assertEquals(listOf(">>> Mandate#10 Assignment#1 - ACCEPTED agent_id=20 channel=api"), events.map { it.formattedMessage })
        assertEquals(Level.INFO, events.single().level)
        assertEquals("agent_id=20 channel=api", kvLogger.toString())
    }

    @Test
    fun `info skips the null values`() {
        val events = capture { log.info(assignment, "DECLINED", mapOf("agent_id" to 20L, "score" to null)) }

        assertEquals(">>> Mandate#10 Assignment#1 - DECLINED agent_id=20", events.single().formattedMessage)
        assertEquals("agent_id=20", kvLogger.toString())
    }

    @Test
    fun `info with kv=false leaves the KVLogger alone`() {
        val events = capture { log.info(assignment, "EXPIRED", mapOf("agent_id" to 20L), kv = false) }

        assertEquals(1, events.size)
        assertEquals("", kvLogger.toString())
    }

    @Test
    fun `debug logs at DEBUG only, and never touches the KVLogger`() {
        val events = capture(Level.DEBUG) { log.debug(assignment, "NOTIFY_SKIPPED", mapOf("status" to "ACCEPTED")) }

        assertEquals(">>> Mandate#10 Assignment#1 - NOTIFY_SKIPPED status=ACCEPTED", events.single().formattedMessage)
        assertEquals(Level.DEBUG, events.single().level)
        assertEquals("", kvLogger.toString())
    }

    @Test
    fun `debug is silent at INFO`() {
        val events = capture(Level.INFO) { log.debug(assignment, "NOTIFY_SKIPPED", mapOf("status" to "ACCEPTED")) }

        assertEquals(0, events.size)
    }

    @Test
    fun `infoMandate writes the mandate line, without the excepted KV keys`() {
        val events = capture {
            log.infoMandate(mandate, "ASSIGNED", mapOf("agent_id" to 20L, "offers" to 2L), kvExcept = setOf("agent_id"))
        }

        assertEquals(">>> Mandate#10 - ASSIGNED agent_id=20 offers=2", events.single().formattedMessage)
        assertEquals("offers=2", kvLogger.toString())
    }

    @Test
    fun `context adds the ids and the status`() {
        log.context(assignment)

        assertEquals("assignment_id=1 assignment_status=ACCEPTED mandate_id=10", kvLogger.toString())
    }

    @Test
    fun `minutesSince floors, and is never negative`() {
        assertEquals(7L, AssignmentLog.minutesSince(Date(0), Date(479_000)))
        assertEquals(0L, AssignmentLog.minutesSince(Date(60_000), Date(0)))
    }

    private fun capture(level: Level = Level.INFO, block: () -> Unit): List<ILoggingEvent> {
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
        return appender.list
    }
}

package com.wutsi.ndopify.security.server.service

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.times
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.platform.mail.verification.EmailAddress
import com.wutsi.ndopify.security.server.dao.ConfirmedEmailRepository
import org.slf4j.LoggerFactory
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ConfirmedEmailServiceTest {
    private val dao = mock<ConfirmedEmailRepository>()
    private val clock = Clock.fixed(Instant.ofEpochMilli(1_700_000_000_000L), ZoneOffset.UTC)
    private val service = ConfirmedEmailService(dao, clock)

    @Test
    fun `confirm upserts the normalized address's hash with the clock's date`() {
        service.confirm("  Ray.Sponsible@GMAIL.com ")

        val hash = argumentCaptor<String>()
        val at = argumentCaptor<Date>()
        verify(dao).upsert(hash.capture(), at.capture())
        assertEquals(EmailAddress.hash("ray.sponsible@gmail.com"), hash.firstValue)
        assertEquals(Date(1_700_000_000_000L), at.firstValue)
    }

    @Test
    fun `confirm is idempotent - a second call runs the same single-statement upsert`() {
        service.confirm("ray.sponsible@gmail.com")
        service.confirm("Ray.Sponsible@gmail.com")

        verify(dao, times(2)).upsert(any(), any())
    }

    @Test
    fun `isConfirmed asks the repository with the normalized hash`() {
        doReturn(true).whenever(dao).existsById(EmailAddress.hash("ray.sponsible@gmail.com"))

        assertTrue(service.isConfirmed("Ray.Sponsible@GMAIL.com"))
        verify(dao).existsById(EmailAddress.hash("ray.sponsible@gmail.com"))

        doReturn(false).whenever(dao).existsById(any())
        assertFalse(service.isConfirmed("ray.sponsible@gmail.com"))
    }

    @Test
    fun `the service logs no address`() {
        val logger = LoggerFactory.getLogger(ConfirmedEmailService::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try {
            service.confirm("ray.sponsible@gmail.com")
            service.isConfirmed("ray.sponsible@gmail.com")
        } finally {
            logger.detachAppender(appender)
        }

        assertTrue(appender.list.none { it.formattedMessage.contains("ray.sponsible@gmail.com") })
    }
}

package com.wutsi.ndopify.onboarding.server.service

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.nhaarman.mockitokotlin2.argumentCaptor
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftRepository
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftEntity
import com.wutsi.ndopify.platform.logger.KVLoggerThreadLocal
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.slf4j.LoggerFactory
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Date
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OnboardingDraftCleanupServiceTest {
    private val clock: Clock = Clock.fixed(Instant.parse("2026-12-18T10:00:00Z"), ZoneOffset.UTC)
    private val cutoff = Date(clock.millis() - 48L * 3_600_000)
    private val draftDao = mock<OnboardingDraftRepository>()
    private val service = OnboardingDraftCleanupService(draftDao, clock, 48)

    private val stale = OnboardingDraftEntity(
        id = 10L,
        agentId = 20L,
        modifiedAt = Date(cutoff.time - 1),
        ownerFirstName = "Marie",
        ownerLastName = "Ngo",
        ownerEmail = "marie.ngo@example.test",
        ownerWhatsapp = "+237670000123",
    )
    private val fresh = OnboardingDraftEntity(
        id = 11L,
        agentId = 30L,
        modifiedAt = Date(cutoff.time + 1),
        ownerFirstName = "Paul",
        ownerLastName = "Mbarga",
        ownerEmail = "paul.mbarga@example.test",
        ownerWhatsapp = "+237670000456",
    )

    @AfterTest
    fun tearDown() {
        TenantContext.remove()
        KVLoggerThreadLocal.remove()
    }

    @Test
    fun `expire deletes only the drafts older than the 48h TTL and returns their count`() {
        TenantContext.set(1L)
        doReturn(listOf(stale)).whenever(draftDao).findByModifiedAtBefore(cutoff)

        val count = service.expire()

        assertEquals(1, count)
        verify(draftDao).findByModifiedAtBefore(cutoff)
        val deleted = argumentCaptor<List<OnboardingDraftEntity>>()
        verify(draftDao).deleteAll(deleted.capture())
        assertEquals(listOf(stale), deleted.firstValue)
        verify(draftDao, never()).deleteAll(listOf(fresh))
        assertEquals(1L, TenantContext.get()) // The tenant context is the caller's and stays untouched
    }

    @Test
    fun `expire deletes nothing when no draft is past the TTL`() {
        doReturn(emptyList<OnboardingDraftEntity>()).whenever(draftDao).findByModifiedAtBefore(cutoff)

        val count = service.expire()

        assertEquals(0, count)
        verify(draftDao).findByModifiedAtBefore(cutoff)
        verify(draftDao).deleteAll(emptyList<OnboardingDraftEntity>())
    }

    @Test
    fun `expire logs only the count, never the drafts' personal data`() {
        doReturn(listOf(stale)).whenever(draftDao).findByModifiedAtBefore(cutoff)
        val logger = LoggerFactory.getLogger(OnboardingDraftCleanupService::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try {
            service.expire()
        } finally {
            logger.detachAppender(appender)
        }

        assertEquals(1, appender.list.size)
        assertEquals("Expired 1 onboarding draft(s)", appender.list.single().formattedMessage)
        assertTrue(
            appender.list.none { event ->
                listOf("Marie", "Ngo", "marie.ngo@example.test", "+237670000123")
                    .any { personal -> event.formattedMessage.contains(personal) }
            },
        )
    }
}

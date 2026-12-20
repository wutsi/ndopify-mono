package com.wutsi.ndopify.onboarding.server.service

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.nhaarman.mockitokotlin2.any
import com.nhaarman.mockitokotlin2.doAnswer
import com.nhaarman.mockitokotlin2.doReturn
import com.nhaarman.mockitokotlin2.doThrow
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.never
import com.nhaarman.mockitokotlin2.verify
import com.nhaarman.mockitokotlin2.whenever
import com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftRepository
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftEntity
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftPhotoEntity
import com.wutsi.ndopify.onboarding.server.domain.OnboardingDraftPolicy
import com.wutsi.ndopify.platform.storage.StorageService
import com.wutsi.ndopify.platform.storage.StorageServiceProvider
import com.wutsi.ndopify.platform.storage.upload.DirectUploadService
import com.wutsi.ndopify.platform.tenant.TenantContext
import org.slf4j.LoggerFactory
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Date
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OnboardingDraftCleanupServiceTest {
    private val clock: Clock = Clock.fixed(Instant.parse("2026-12-18T10:00:00Z"), ZoneOffset.UTC)
    private val now = Date(clock.millis())
    private val cutoff = Date(now.time - 48L * 3_600_000)
    private val draftDao = mock<OnboardingDraftRepository>()
    private val discardService = mock<OnboardingDraftDiscardService>()
    private val service = OnboardingDraftCleanupService(draftDao, discardService, OnboardingDraftPolicy(48), clock)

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

    @BeforeTest
    fun setUp() {
        TenantContext.set(1L)
    }

    @AfterTest
    fun tearDown() {
        TenantContext.remove()
    }

    @Test
    fun `AC5 - cleanup purges drafts older than the configured window and keeps fresh drafts`() {
        doReturn(listOf(stale)).whenever(draftDao).findByModifiedAtBefore(cutoff)

        val count = service.expire()

        assertEquals(1, count)
        verify(draftDao).findByModifiedAtBefore(cutoff)
        verify(discardService).discard(10L)
        verify(discardService, never()).discard(11L)
        assertEquals(1L, TenantContext.get()) // The tenant context is the caller's and stays untouched
    }

    @Test
    fun `AC5 - cleanup follows the configured window`() {
        val thirtyHoursOld = OnboardingDraftEntity(
            id = 12L,
            agentId = 40L,
            modifiedAt = Date(now.time - 30L * 3_600_000L),
        )
        doAnswer { invocation ->
            val threshold = invocation.getArgument<Date>(0)
            listOf(thirtyHoursOld).filter { it.modifiedAt.before(threshold) }
        }.whenever(draftDao).findByModifiedAtBefore(any())
        val cleanupFor24 = OnboardingDraftCleanupService(draftDao, discardService, OnboardingDraftPolicy(24), clock)

        val purgedFor24 = cleanupFor24.expire()
        val purgedFor48 = service.expire()

        assertEquals(1, purgedFor24)
        assertEquals(0, purgedFor48)
        verify(draftDao).findByModifiedAtBefore(Date(now.time - 24L * 3_600_000L))
        verify(draftDao).findByModifiedAtBefore(Date(now.time - 48L * 3_600_000L))
        verify(discardService).discard(12L)
    }

    @Test
    fun `expire deletes nothing when no draft is past the window`() {
        doReturn(emptyList<OnboardingDraftEntity>()).whenever(draftDao).findByModifiedAtBefore(cutoff)

        val count = service.expire()

        assertEquals(0, count)
        verify(draftDao).findByModifiedAtBefore(cutoff)
        verify(discardService, never()).discard(any())
    }

    @Test
    fun `AC5 - one draft discard failure does not stop the purge`() {
        val second = stale.copy(id = 13L, agentId = 50L)
        doReturn(listOf(stale, second)).whenever(draftDao).findByModifiedAtBefore(cutoff)
        doThrow(RuntimeException("delete failed for ${stale.ownerFirstName}")).whenever(discardService).discard(10L)
        val logger = LoggerFactory.getLogger(OnboardingDraftCleanupService::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try {
            val count = service.expire()
            assertEquals(1, count)
        } finally {
            logger.detachAppender(appender)
        }

        verify(discardService).discard(10L)
        verify(discardService).discard(13L)
        val messages = appender.list.map { it.formattedMessage }
        assertTrue(messages.any { it.contains("Failed to purge expired onboarding draft#10") }, messages.toString())
        assertTrue(messages.any { it.contains("Expired 1 onboarding draft(s)") }, messages.toString())
        messages.forEach { message ->
            for (secret in listOf("Marie", "Ngo", "marie.ngo@example.test", "+237670000123", "delete failed")) {
                assertFalse(message.contains(secret), "log leaked '$secret': $message")
            }
        }
    }

    @Test
    fun `AC6 - cleanup deletes stored photos of expired drafts and keeps fresh files`() {
        val photoService = mock<OnboardingPhotoService>()
        val realDiscard = OnboardingDraftDiscardService(draftDao, photoService)
        val cleanup = OnboardingDraftCleanupService(draftDao, realDiscard, OnboardingDraftPolicy(48), clock)
        val expiredPhoto = OnboardingDraftPhotoEntity(
            id = 1L,
            draftId = 10L,
            path = "onboarding/drafts/10/first.png",
            mimeType = "image/png",
            sizeBytes = 42L,
        )
        doReturn(listOf(stale)).whenever(draftDao).findByModifiedAtBefore(cutoff)
        doReturn(listOf(expiredPhoto)).whenever(photoService).list(10L)

        val count = cleanup.expire()

        assertEquals(1, count)
        verify(photoService).list(10L)
        verify(draftDao).deleteById(10L)
        verify(photoService).deleteStored(listOf(expiredPhoto.path))
        verify(photoService, never()).list(fresh.id!!)
        verify(draftDao, never()).deleteById(fresh.id!!)
        verify(photoService, never()).deleteStored(listOf("onboarding/drafts/11/fresh.png"))
    }

    @Test
    fun `AC6 - a storage delete failure does not fail the purge and logs no path`() {
        val storage = mock<StorageService>()
        val storageProvider = mock<StorageServiceProvider>()
        doReturn(storage).whenever(storageProvider).get()
        val draftPhotoDao = mock<com.wutsi.ndopify.onboarding.server.dao.OnboardingDraftPhotoRepository>()
        val photoService = OnboardingPhotoService(
            draftPhotoDao,
            mock<DirectUploadService>(),
            storageProvider,
            clock,
        )
        val realDiscard = OnboardingDraftDiscardService(draftDao, photoService)
        val cleanup = OnboardingDraftCleanupService(draftDao, realDiscard, OnboardingDraftPolicy(48), clock)
        val path = "onboarding/drafts/10/secret-photo.jpg"
        doReturn(listOf(stale)).whenever(draftDao).findByModifiedAtBefore(cutoff)
        doReturn(
            listOf(
                OnboardingDraftPhotoEntity(
                    id = 1L,
                    draftId = 10L,
                    path = path,
                    mimeType = "image/jpeg",
                    sizeBytes = 42L,
                ),
            ),
        ).whenever(draftPhotoDao).findByDraftIdOrderById(10L)
        doThrow(RuntimeException("storage down")).whenever(storage).delete(path)
        val logger = LoggerFactory.getLogger(OnboardingPhotoService::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try {
            val count = cleanup.expire()
            assertEquals(1, count)
        } finally {
            logger.detachAppender(appender)
        }

        verify(draftDao).deleteById(10L)
        verify(storage).delete(path)
        assertTrue(appender.list.any { it.formattedMessage.contains("Failed to delete 1 of 1") })
        appender.list.forEach { event ->
            for (secret in listOf("secret-photo", "onboarding/drafts/10")) {
                assertFalse(event.formattedMessage.contains(secret), event.formattedMessage)
            }
        }
    }

    @Test
    fun `AC6 - expire logs only counts and failing ids, never the drafts' personal data`() {
        doReturn(listOf(stale)).whenever(draftDao).findByModifiedAtBefore(cutoff)
        val logger = LoggerFactory.getLogger(OnboardingDraftCleanupService::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        try {
            service.expire()
        } finally {
            logger.detachAppender(appender)
        }

        assertEquals(listOf("Expired 1 onboarding draft(s)"), appender.list.map { it.formattedMessage })
        assertTrue(
            appender.list.none { event ->
                listOf("Marie", "Ngo", "marie.ngo@example.test", "+237670000123")
                    .any { personal -> event.formattedMessage.contains(personal) }
            },
        )
    }
}
